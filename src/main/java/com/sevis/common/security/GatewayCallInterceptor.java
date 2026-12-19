package com.sevis.common.security;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.io.IOException;

public class GatewayCallInterceptor implements ClientHttpRequestInterceptor {

    private final GatewaySigner signer;

    public GatewayCallInterceptor(GatewaySigner signer) {
        this.signer = signer;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
        if (request.getHeaders().containsKey(GatewaySigner.SIGNATURE)) return execution.execute(request, body);
        Caller caller;
        String actingId = request.getHeaders().getFirst(GatewaySigner.USER_ID);
        if (actingId != null) {
            caller = Caller.dealer(Long.valueOf(actingId.trim()));
        } else {
            RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
            Object c = attrs == null ? null : attrs.getAttribute(Caller.ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
            caller = c instanceof Caller cc ? cc : Caller.internal();
        }
        signer.headers(caller).forEach((k, v) -> request.getHeaders().set(k, v));
        return execution.execute(request, body);
    }
}
