package gr.dit.hua.Foodie.core.port.impl;

import gr.dit.hua.Foodie.core.port.SmsNotificationPort;
import gr.dit.hua.Foodie.core.port.dto.SendSmsRequest;
import gr.dit.hua.Foodie.core.port.dto.SendSmsResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Sends SMS notifications through the external NOC service and propagates
 * the current request correlation ID to that service.
 */
@Service
public class SmsNotificationPortImpl implements SmsNotificationPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(SmsNotificationPortImpl.class);
    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String apiToken;

    public SmsNotificationPortImpl(@Qualifier("restTemplate") final RestTemplate restTemplate, @Value("${foodie.noc.base-url:http://localhost:8081}") final String baseUrl, @Value("${foodie.noc.api-token:}") final String apiToken) {
        if (restTemplate == null) throw new NullPointerException();
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
        this.apiToken = apiToken;
    }

    /**
     * Sends an SMS and reports whether the NOC service accepted it.
     *
     * @param e164 recipient phone number in E.164 format
     * @param content SMS message content
     * @return {@code true} when the NOC response indicates that the SMS was sent
     * @throws NullPointerException if either argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank or the NOC rejects the request
     * @throws IllegalStateException if the NOC response is invalid or communication fails
     */
    @Override
    public boolean sendSms(final String e164, final String content) {
        if (e164 == null) throw new NullPointerException();
        if (e164.isBlank()) throw new IllegalArgumentException();
        if (content == null) throw new NullPointerException();
        if (content.isBlank()) throw new IllegalArgumentException();

        // Configures the HTTP headers and authentication.
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String requestId = MDC.get("requestId");
        if (requestId != null && !requestId.isBlank()) headers.set("X-Request-ID", requestId);
        LOGGER.info("outbound_request service=NOC operation=send_sms requestId={}", requestId);

        if (apiToken != null && !apiToken.isBlank()) headers.setBearerAuth(apiToken);


        // Creates the SMS request payload.
        SendSmsRequest body = new SendSmsRequest(e164, content);
        HttpEntity<SendSmsRequest> entity = new HttpEntity<>(body, headers);

        try {
            // Sends the SMS request to the external NOC service.
            ResponseEntity<SendSmsResult> response = restTemplate.postForEntity(baseUrl + "/api/v1/sms", entity, SendSmsResult.class);
            // Checks the response and returns the sending result.
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                boolean sent = response.getBody().sent();
                LOGGER.info("outbound_response service=NOC operation=send_sms requestId={} status={} sent={}", requestId, response.getStatusCode(), sent);
                return sent;
            }
            throw new IllegalStateException("Unexpected NOC response: " + response.getStatusCode());
        } catch (HttpClientErrorException ex) {
            LOGGER.warn("outbound_error service=NOC operation=send_sms requestId={} status={}", requestId, ex.getStatusCode());
            throw new IllegalArgumentException("NOC rejected SMS request: " + ex.getStatusCode(), ex);
        } catch (RestClientException ex) {
            LOGGER.warn("outbound_error service=NOC operation=send_sms requestId={} errorType={}", requestId, ex.getClass().getSimpleName());
            throw new IllegalStateException("NOC SMS timeout or service error", ex);
        }
    }
}
