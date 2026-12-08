package com.quickbill.billing;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.quickbill.cache.ProductCacheService;
import com.quickbill.category.entity.Category;
import com.quickbill.category.repository.CategoryRepository;
import com.quickbill.notification.RedisAlertService;
import com.quickbill.product.entity.Product;
import com.quickbill.product.repository.ProductRepository;
import com.quickbill.user.entity.Role;
import com.quickbill.user.entity.User;
import com.quickbill.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BillIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private JavaMailSender javaMailSender;

    @MockitoBean
    private ProductCacheService productCacheService;

    @MockitoBean
    private RedisAlertService redisAlertService;

    private Product testProduct;

    @BeforeEach
    void setUp() {
        if (!userRepository.existsByEmail("cashier@test.com")) {
            userRepository.save(User.builder()
                    .fullName("Test Cashier")
                    .email("cashier@test.com")
                    .phone("8888888888")
                    .passwordHash(passwordEncoder.encode("CashierPass123"))
                    .role(Role.CASHIER)
                    .isActive(true)
                    .build());
        }

        Category category = categoryRepository.findByIsActiveTrue().stream()
                .findFirst()
                .orElseGet(() -> categoryRepository.save(Category.builder()
                        .name("Groceries")
                        .description("Daily items")
                        .isActive(true)
                        .build()));

        testProduct = productRepository.findByBarcode("TEST-BARCODE-1")
                .orElseGet(() -> productRepository.save(Product.builder()
                        .name("Basmati Rice")
                        .barcode("TEST-BARCODE-1")
                        .purchasePrice(new BigDecimal("80.00"))
                        .sellingPrice(new BigDecimal("100.00"))
                        .stockQuantity(20)
                        .minimumStockLevel(5)
                        .category(category)
                        .isActive(true)
                        .build()));

        testProduct.setStockQuantity(20);
        testProduct.setIsActive(true);
        testProduct = productRepository.save(testProduct);
    }

    @Test
    void endToEndBillingFlow_enforcesRbacDeductsStockSummarizesAndRestoresOnCancel() throws Exception {
        // 1. Unauthenticated request returns 401
        mockMvc.perform(get("/api/bills"))
                .andExpect(status().isUnauthorized());

        String cashierToken = login("cashier@test.com", "CashierPass123");
        String adminToken = login("admin@test.com", "AdminPass123");

        // 2. Invalid sortBy returns 400 ErrorResponse (not 500)
        mockMvc.perform(get("/api/products?sortBy=nonExistentField")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // 3. Cashier creates a bill (2 x 100 = 200, discount 20, tax 10% on 180 = 18, total = 198)
        String createBillBody = """
                {
                  "customerName": "Ravi",
                  "customerPhone": "9123456789",
                  "discountAmount": 20.00,
                  "taxRate": 10.00,
                  "paymentMethod": "CASH",
                  "amountPaid": 200.00,
                  "items": [
                    { "productId": %d, "quantity": 2 }
                  ]
                }
                """.formatted(testProduct.getId());

        MvcResult billResult = mockMvc.perform(post("/api/bills")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBillBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subtotal").value(200.00))
                .andExpect(jsonPath("$.taxAmount").value(18.00))
                .andExpect(jsonPath("$.totalAmount").value(198.00))
                .andExpect(jsonPath("$.changeAmount").value(2.00))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn();

        JsonNode billJson = objectMapper.readTree(billResult.getResponse().getContentAsString());
        long billId = billJson.get("id").asLong();

        Product afterSale = productRepository.findById(testProduct.getId()).orElseThrow();
        assertEquals(18, afterSale.getStockQuantity());

        // 4. Cashier cannot view sales summary or cancel bills (403)
        mockMvc.perform(get("/api/bills/summary")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/bills/" + billId + "/cancel")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Mistake\"}"))
                .andExpect(status().isForbidden());

        // 5. Admin views sales summary -> completedBillsCount >= 1
        mockMvc.perform(get("/api/bills/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedBillsCount").value(1))
                .andExpect(jsonPath("$.netRevenue").value(198.00))
                .andExpect(jsonPath("$.estimatedProfit").value(20.00));

        // 6. Admin cancels bill -> status CANCELLED and stock restored to 20
        mockMvc.perform(post("/api/bills/" + billId + "/cancel")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Customer cancelled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        Product afterCancel = productRepository.findById(testProduct.getId()).orElseThrow();
        assertEquals(20, afterCancel.getStockQuantity());
    }

    private String login(String email, String password) throws Exception {
        String body = """
                { "email": "%s", "password": "%s" }
                """.formatted(email, password);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token").asText();
    }
}

