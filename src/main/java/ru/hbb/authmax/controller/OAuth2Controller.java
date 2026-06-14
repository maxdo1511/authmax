package ru.hbb.authmax.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.view.RedirectView;
import ru.hbb.authmax.service.oauth.OAuth2Service;

/**
 * Browser-facing OAuth2 endpoints. The user agent hits {@code /authorize/{provider}} to
 * start the flow, then is redirected back to {@code /callback/{provider}} by the provider.
 * Tokens are passed to the SPA via URL fragment (never query string — that lands in logs).
 */
@RestController
@RequestMapping("/api/v1/oauth2")
@RequiredArgsConstructor
@Slf4j
public class OAuth2Controller {

    private final OAuth2Service oAuth2Service;

    @GetMapping("/authorize/{provider}")
    public RedirectView authorize(
            @PathVariable String provider,
            @RequestParam("tenant") String tenantKey,
            @RequestParam(value = "redirect", required = false) String postLoginRedirect) {
        String url = oAuth2Service.buildAuthorizationUrl(tenantKey, provider, postLoginRedirect);
        return new RedirectView(url);
    }

    @GetMapping("/callback/{provider}")
    public RedirectView callback(
            @PathVariable String provider,
            @RequestParam("code") String code,
            @RequestParam("state") String state,
            HttpServletRequest request) {
        OAuth2Service.CallbackResult result = oAuth2Service.handleCallback(
                provider, code, state,
                request.getHeader("User-Agent"),
                request.getRemoteAddr());
        return new RedirectView(result.buildRedirectUrl());
    }
}
