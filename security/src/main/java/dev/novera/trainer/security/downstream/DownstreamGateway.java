package dev.novera.trainer.security.downstream;

import org.springframework.web.client.RestClient;

public class DownstreamGateway {
    private final RestClient http;
    private final ClientCredentialsProvider tokens;
    private final String invoicesUrl;

    public DownstreamGateway(RestClient http, ClientCredentialsProvider tokens, String apiBaseUrl) {
        this.http = http;
        this.tokens = tokens;
        this.invoicesUrl = apiBaseUrl + "/invoices/1";
    }

    /**
     * @param incomingUserAuthorization the end-user Authorization header; must NOT be copied downstream
     */
    public String fetchInvoice(String incomingUserAuthorization) {
        return http.get()
                .uri(invoicesUrl)
                .header("Authorization", "Bearer " + tokens.bearer())
                .retrieve()
                .body(String.class);
    }
}
