package coffee.astroneko.backend.integration;

import static org.junit.jupiter.api.Assertions.*;

import coffee.astroneko.backend.dto.request.CreateMenuItemRequest;
import coffee.astroneko.backend.dto.request.UpdateMenuItemRequest;
import coffee.astroneko.backend.dto.response.MenuItemResponse;
import coffee.astroneko.backend.repository.MenuItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureWebMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@AutoConfigureWebMvc
@SuppressWarnings("resource") // TestRestTemplate usage sometimes triggers a false-positive resource leak warning
class MenuManagementIntegrationTest {

  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
    "postgres:16-alpine"
  )
    .withDatabaseName("testdb")
    .withUsername("test")
    .withPassword("test");

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
  }

  @LocalServerPort
  private int port;

  @Autowired
  private TestRestTemplate restTemplate;

  @Autowired
  private MenuItemRepository menuItemRepository;

  private String baseUrl;

  @BeforeEach
  void setUp() {
    baseUrl = "http://localhost:" + port;
    menuItemRepository.deleteAll();
  }

  @Test
  @Transactional
  void testFullCrudWorkflow() {
    // 1. Test GET empty menu
    ResponseEntity<MenuItemResponse[]> emptyResponse =
      restTemplate.getForEntity(
        baseUrl + "/api/v1/expose/menu",
        MenuItemResponse[].class
      );
    assertEquals(HttpStatus.OK, emptyResponse.getStatusCode());
    MenuItemResponse[] emptyResponseBody = java.util.Objects.requireNonNull(
      emptyResponse.getBody()
    );
    assertEquals(0, emptyResponseBody.length);

    // 2. Test CREATE menu item
    CreateMenuItemRequest createRequest = new CreateMenuItemRequest(
      "Espresso",
      "Strong concentrated coffee",
      2.50,
      coffee.astroneko.backend.entity.MenuItem.ItemType.COFFEE,
      "/placeholder/espresso.jpg"
    );
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    HttpEntity<CreateMenuItemRequest> createEntity = new HttpEntity<>(
      createRequest,
      headers
    );

    ResponseEntity<MenuItemResponse> createResponse =
      restTemplate.postForEntity(
        baseUrl + "/api/v1/secure/menu",
        createEntity,
        MenuItemResponse.class
      );
    assertEquals(HttpStatus.CREATED, createResponse.getStatusCode());
    MenuItemResponse createResponseBody = java.util.Objects.requireNonNull(
      createResponse.getBody()
    );
    assertEquals("Espresso", createResponseBody.getName());
    assertEquals(2.50, createResponseBody.getPrice());
    Long createdId = createResponseBody.getId();

    // 3. Test GET menu with item
    ResponseEntity<MenuItemResponse[]> menuResponse = restTemplate.getForEntity(
      baseUrl + "/api/v1/expose/menu",
      MenuItemResponse[].class
    );
    assertEquals(HttpStatus.OK, menuResponse.getStatusCode());
    MenuItemResponse[] menuResponseBody = java.util.Objects.requireNonNull(
      menuResponse.getBody()
    );
    assertEquals(1, menuResponseBody.length);
    assertNotNull(menuResponseBody[0]);
    assertEquals("Espresso", menuResponseBody[0].getName());

    // 4. Test GET by ID
    ResponseEntity<MenuItemResponse> getByIdResponse =
      restTemplate.getForEntity(
        baseUrl + "/api/v1/secure/menu/" + createdId,
        MenuItemResponse.class
      );
    assertEquals(HttpStatus.OK, getByIdResponse.getStatusCode());
    MenuItemResponse getByIdResponseBody = java.util.Objects.requireNonNull(
      getByIdResponse.getBody()
    );
    assertEquals("Espresso", getByIdResponseBody.getName());

    // 5. Test UPDATE
    UpdateMenuItemRequest updateRequest = new UpdateMenuItemRequest(
      "Double Espresso",
      "Extra strong concentrated coffee",
      3.00,
      coffee.astroneko.backend.entity.MenuItem.ItemType.COFFEE,
      "/placeholder/double-espresso.jpg"
    );
    HttpEntity<UpdateMenuItemRequest> updateEntity = new HttpEntity<>(
      updateRequest,
      headers
    );

    ResponseEntity<MenuItemResponse> updateResponse = restTemplate.exchange(
      baseUrl + "/api/v1/secure/menu/" + createdId,
      HttpMethod.PUT,
      updateEntity,
      MenuItemResponse.class
    );
    assertEquals(HttpStatus.OK, updateResponse.getStatusCode());
    MenuItemResponse updateResponseBody = java.util.Objects.requireNonNull(
      updateResponse.getBody()
    );
    assertEquals("Double Espresso", updateResponseBody.getName());
    assertEquals(3.00, updateResponseBody.getPrice());

    // 6. Test DELETE
    ResponseEntity<Void> deleteResponse = restTemplate.exchange(
      baseUrl + "/api/v1/secure/menu/" + createdId,
      HttpMethod.DELETE,
      null,
      Void.class
    );
    assertEquals(HttpStatus.NO_CONTENT, deleteResponse.getStatusCode());

    // 7. Verify deletion - GET by ID should return 404
    ResponseEntity<MenuItemResponse> notFoundResponse =
      restTemplate.getForEntity(
        baseUrl + "/api/v1/secure/menu/" + createdId,
        MenuItemResponse.class
      );
    assertEquals(HttpStatus.NOT_FOUND, notFoundResponse.getStatusCode());

    // 8. Verify menu is empty again
    ResponseEntity<MenuItemResponse[]> finalMenuResponse =
      restTemplate.getForEntity(
        baseUrl + "/api/v1/expose/menu",
        MenuItemResponse[].class
      );
    assertEquals(HttpStatus.OK, finalMenuResponse.getStatusCode());
    MenuItemResponse[] finalMenuResponseBody = java.util.Objects.requireNonNull(
      finalMenuResponse.getBody()
    );
    assertEquals(0, finalMenuResponseBody.length);
  }

  @Test
  void testValidationErrors() {
    // Test with invalid data (empty name, negative price)
    CreateMenuItemRequest invalidRequest = new CreateMenuItemRequest(
      "",
      "",
      -1.0,
      coffee.astroneko.backend.entity.MenuItem.ItemType.COFFEE,
      ""
    );
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    HttpEntity<CreateMenuItemRequest> entity = new HttpEntity<>(
      invalidRequest,
      headers
    );

    ResponseEntity<String> response = restTemplate.postForEntity(
      baseUrl + "/api/v1/secure/menu",
      entity,
      String.class
    );
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
  }

  @Test
  void testNotFoundScenarios() {
    // Test GET by non-existent ID
    ResponseEntity<MenuItemResponse> getResponse = restTemplate.getForEntity(
      baseUrl + "/api/v1/secure/menu/999",
      MenuItemResponse.class
    );
    assertEquals(HttpStatus.NOT_FOUND, getResponse.getStatusCode());

    // Test UPDATE non-existent item
    UpdateMenuItemRequest updateRequest = new UpdateMenuItemRequest(
      "Test",
      "Test description",
      1.0,
      coffee.astroneko.backend.entity.MenuItem.ItemType.COFFEE,
      "/placeholder/test.jpg"
    );
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    HttpEntity<UpdateMenuItemRequest> updateEntity = new HttpEntity<>(
      updateRequest,
      headers
    );

    ResponseEntity<MenuItemResponse> updateResponse = restTemplate.exchange(
      baseUrl + "/api/v1/secure/menu/999",
      HttpMethod.PUT,
      updateEntity,
      MenuItemResponse.class
    );
    assertEquals(HttpStatus.NOT_FOUND, updateResponse.getStatusCode());

    // Test DELETE non-existent item
    ResponseEntity<Void> deleteResponse = restTemplate.exchange(
      baseUrl + "/api/v1/secure/menu/999",
      HttpMethod.DELETE,
      null,
      Void.class
    );
    assertEquals(HttpStatus.NOT_FOUND, deleteResponse.getStatusCode());
  }
}
