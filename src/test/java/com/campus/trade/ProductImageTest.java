package com.campus.trade;

import com.campus.trade.dto.AuthResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ProductImageTest {
    @TempDir static Path uploadDir;
    @DynamicPropertySource static void uploadProperties(DynamicPropertyRegistry registry) { registry.add("app.upload.dir", () -> uploadDir.toString()); }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test void uploadPngAndPubliclyReadIt() throws Exception {
        AuthResponse user = register("image-upload-user");
        byte[] png = Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aW3sAAAAASUVORK5CYII=");
        String body = mvc.perform(multipart("/api/uploads/image").file(new MockMultipartFile("file", "tiny.png", "image/png", png)).header("Authorization", "Bearer " + user.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.startsWith("/uploads/"))).andReturn().getResponse().getContentAsString();
        String url = json.readTree(body).path("data").path("url").asText();
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().bytes(png));
    }

    @Test void rejectsOversizedAndInvalidUploadsAndAnonymousUser() throws Exception {
        AuthResponse user = register("image-invalid-user");
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];
        mvc.perform(multipart("/api/uploads/image").file(new MockMultipartFile("file", "large.png", "image/png", oversized)).header("Authorization", "Bearer " + user.token()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
        mvc.perform(multipart("/api/uploads/image").file(new MockMultipartFile("file", "note.txt", "text/plain", "hello".getBytes())).header("Authorization", "Bearer " + user.token()))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/uploads/image").file(new MockMultipartFile("file", "fake.png", "image/png", "not a png".getBytes())).header("Authorization", "Bearer " + user.token()))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/uploads/image").file(new MockMultipartFile("file", "tiny.png", "image/png", new byte[]{1})))
                .andExpect(status().isUnauthorized());
    }

    @Test void productImageUrlIsOptionalAndValidated() throws Exception {
        AuthResponse user = register("image-product-user");
        String imageUrl = "/uploads/sample-1.png";
        String withImage = productJson(user, imageUrl);
        long id = json.readTree(withImage).path("data").path("id").asLong();
        mvc.perform(get("/api/products/" + id).header("Authorization", "Bearer " + user.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.imageUrl").value(imageUrl));
        mvc.perform(post("/api/products").header("Authorization", "Bearer " + user.token()).contentType(MediaType.APPLICATION_JSON).content(productBody(null)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.imageUrl").value(org.hamcrest.Matchers.nullValue()));
        for (String invalid : new String[]{"http://evil/x.jpg", "../escape.png"}) {
            mvc.perform(post("/api/products").header("Authorization", "Bearer " + user.token()).contentType(MediaType.APPLICATION_JSON).content(productBody(invalid))).andExpect(status().isBadRequest());
        }
    }

    private AuthResponse register(String username) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("username", username, "password", "secret-pass-1", "nickname", username))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readValue(json.readTree(body).path("data").toString(), AuthResponse.class);
    }
    private String productBody(String imageUrl) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>(Map.of("category", "生活用品", "title", "image product", "description", "test", "price", 20, "stock", 1));
        if (imageUrl != null) body.put("imageUrl", imageUrl);
        return json.writeValueAsString(body);
    }
    private String productJson(AuthResponse user, String imageUrl) throws Exception {
        return mvc.perform(post("/api/products").header("Authorization", "Bearer " + user.token()).contentType(MediaType.APPLICATION_JSON).content(productBody(imageUrl))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
