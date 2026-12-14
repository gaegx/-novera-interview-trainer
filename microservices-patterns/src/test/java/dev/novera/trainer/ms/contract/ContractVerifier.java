package dev.novera.trainer.ms.contract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pact-style check: a consumer contract is replayed against the provider.
 * Spring Cloud Contract and Pact JVM are the production equivalents of this harness.
 */
public final class ContractVerifier {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ContractVerifier() {
    }

    public static void verify(String contractJson, MockMvc mockMvc) throws Exception {
        JsonNode root = MAPPER.readTree(contractJson);
        for (JsonNode interaction : root.withArray("interactions")) {
            JsonNode http = interaction.get("request");
            JsonNode response = interaction.get("response");
            mockMvc.perform(request(HttpMethod.valueOf(http.get("method").asText()), http.get("path").asText()))
                    .andExpect(status().is(response.get("status").asInt()))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(content().json(response.get("body").toString()));
        }
    }
}
