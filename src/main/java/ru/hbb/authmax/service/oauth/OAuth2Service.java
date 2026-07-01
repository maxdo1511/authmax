package ru.hbb.authmax.service.oauth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import ru.hbb.authmax.config.OAuthProperties;
import ru.hbb.authmax.dto.response.auth.AuthResponse;
import ru.hbb.authmax.entity.*;
import ru.hbb.authmax.exception.AuthmaxException;
import ru.hbb.authmax.exception.InvalidTokenException;
import ru.hbb.authmax.exception.TenantNotFoundException;
import ru.hbb.authmax.repository.*;
import ru.hbb.authmax.service.auth.AuthenticationService;
import ru.hbb.authmax.service.auth.JwtService;
import ru.hbb.authmax.service.tenant.InvitationService;
import ru.hbb.authmax.service.tenant.RegistrationPolicyService;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class OAuth2Service {

    private final OAuthProviderRepository providerRepository;
    private final OAuthConnectionRepository connectionRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UserTenantRepository userTenantRepository;
    private final OAuthAdapterRegistry adapters;
    private final JwtService jwtService;
    private final AuthenticationService authenticationService;
    private final RegistrationPolicyService registrationPolicyService;
    private final InvitationService invitationService;
    private final OAuthProperties oauthProperties;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * Build the provider's authorize URL the browser should be redirected to.
     */
    public String buildAuthorizationUrl(String tenantKey, String providerName, String postLoginRedirect) {
        Tenant tenant = tenantRepository.findActiveByTenantKey(tenantKey)
                .orElseThrow(() -> TenantNotFoundException.byKey(tenantKey));
        if (!Boolean.TRUE.equals(tenant.getAllowOauth())) {
            throw new AuthmaxException("OAuth is disabled for this tenant",
                    "OAUTH_DISABLED", org.springframework.http.HttpStatus.FORBIDDEN);
        }
        String pname = providerName.toUpperCase();
        OAuthProviderAdapter adapter = adapters.require(pname);
        OAuthProvider provider = providerRepository.findByTenantAndProviderName(tenant, pname)
                .orElseThrow(() -> new AuthmaxException(
                        "OAuth provider " + pname + " not configured for tenant " + tenantKey,
                        "OAUTH_PROVIDER_NOT_FOUND",
                        org.springframework.http.HttpStatus.NOT_FOUND));
        if (!Boolean.TRUE.equals(provider.getIsActive())) {
            throw new AuthmaxException("OAuth provider is inactive",
                    "OAUTH_PROVIDER_INACTIVE", org.springframework.http.HttpStatus.FORBIDDEN);
        }

        String redirect = resolvePostLoginRedirect(postLoginRedirect);
        long ttlMs = oauthProperties.getStateTtlSeconds() * 1000L;
        String state = jwtService.generateOAuthState(tenantKey, pname, redirect, ttlMs);

        String authUri = firstNonBlank(provider.getAuthorizationUri(), adapter.defaultAuthorizationUri());
        List<String> scopes = provider.getScopes() != null && !provider.getScopes().isEmpty()
                ? provider.getScopes() : adapter.defaultScopes();

        return UriComponentsBuilder.fromUriString(authUri)
                .queryParam("response_type", "code")
                .queryParam("client_id", provider.getClientId())
                .queryParam("redirect_uri", buildCallbackUri(pname))
                .queryParam("scope", String.join(" ", scopes))
                .queryParam("state", state)
                .build().toUriString();
    }

    /**
     * Resume the OAuth flow: validate state, exchange code for tokens, fetch user info, find or
     * create the {@link User}/{@link OAuthConnection}/{@link UserTenant} triple, then mint our
     * own JWT pair.
     *
     * @return where the browser should be redirected next — typically the SPA's
     *         {@code postLoginRedirect} with the access/refresh tokens in the URL fragment.
     */
    @Transactional
    public CallbackResult handleCallback(String providerName, String code, String stateToken,
                                        String userAgent, String ipAddress) {
        Claims state;
        try {
            state = jwtService.validateToken(stateToken);
        } catch (Exception e) {
            throw new InvalidTokenException("Invalid OAuth state");
        }
        if (!"oauth-state".equals(state.get("purpose", String.class))) {
            throw new InvalidTokenException("State token is not for OAuth");
        }

        String tenantKey = state.get("tenant", String.class);
        String pname = state.get("provider", String.class);
        String postLoginRedirect = state.get("redirect", String.class);
        if (!providerName.equalsIgnoreCase(pname)) {
            throw new InvalidTokenException("State/provider mismatch");
        }

        Tenant tenant = tenantRepository.findActiveByTenantKey(tenantKey)
                .orElseThrow(() -> TenantNotFoundException.byKey(tenantKey));
        OAuthProviderAdapter adapter = adapters.require(pname);
        OAuthProvider provider = providerRepository.findByTenantAndProviderName(tenant, pname)
                .orElseThrow(() -> new AuthmaxException(
                        "OAuth provider not configured", "OAUTH_PROVIDER_NOT_FOUND",
                        org.springframework.http.HttpStatus.NOT_FOUND));

        TokenResponse tokens = exchangeCode(provider, adapter, code);
        OAuthUserInfo userInfo = fetchUserInfo(provider, adapter, tokens.accessToken());

        if (userInfo.providerUserId() == null || userInfo.providerUserId().isBlank()) {
            throw new AuthmaxException("OAuth provider did not return a user id",
                    "OAUTH_USERINFO_EMPTY", org.springframework.http.HttpStatus.BAD_GATEWAY);
        }

        OAuthConnection connection = connectionRepository
                .findByProviderAndProviderUserIdAndTenantId(pname, userInfo.providerUserId(), tenant.getId())
                .orElse(null);

        // Resolve the existing user (by connection or email) without creating anything yet.
        User user = null;
        if (connection != null) {
            user = connection.getUser();
        } else if (userInfo.email() != null) {
            user = userRepository.findActiveByEmail(userInfo.email()).orElse(null);
        }

        boolean membershipExists = user != null
                && userTenantRepository.findByUserAndTenantAndIsActiveTrue(user, tenant).isPresent();

        // Creating a user or a new tenant membership counts as account creation → gate it by the
        // tenant's registration policy. Returning members (membership already present) are exempt.
        TenantInvitation oauthInvite = null;
        if (user == null || !membershipExists) {
            oauthInvite = gateOauthProvisioning(tenant, userInfo.email());
        }

        if (user == null) {
            user = createUserFromOAuth(userInfo);
            connection = saveConnection(provider, tenant, user, userInfo, tokens);
        } else if (connection == null) {
            // Same email already exists in our DB → link to that account. Trust the OAuth
            // provider's email verification.
            connection = saveConnection(provider, tenant, user, userInfo, tokens);
        }

        final User resolvedUser = user;
        final TenantInvitation invite = oauthInvite;
        UserTenant userTenant = userTenantRepository
                .findByUserAndTenantAndIsActiveTrue(resolvedUser, tenant)
                .orElseGet(() -> {
                    UserTenant created = userTenantRepository.save(UserTenant.builder()
                            .user(resolvedUser)
                            .tenant(tenant)
                            .role(invite != null ? invite.getRole() : UserRole.USER)
                            .twoFaEnabled(false)
                            .isActive(true)
                            .build());
                    if (invite != null) {
                        invitationService.accept(invite);
                    }
                    return created;
                });

        // Touch updated_at + persist new access/refresh tokens for the connection.
        connection.setAccessToken(tokens.accessToken());
        connection.setRefreshToken(tokens.refreshToken());
        if (tokens.expiresInSeconds() != null) {
            connection.setExpiresAt(LocalDateTime.now().plusSeconds(tokens.expiresInSeconds()));
        }
        connectionRepository.save(connection);

        AuthResponse auth = authenticationService.finalizeLogin(user, userTenant, tenant,
                null, userAgent, ipAddress);
        return new CallbackResult(auth, postLoginRedirect);
    }

    /**
     * Enforce the tenant's registration policy when an OAuth login would create a new user or a
     * new tenant membership. Mirrors the password-registration gating.
     *
     * @return the pending invitation under INVITE_ONLY, otherwise {@code null}.
     */
    private TenantInvitation gateOauthProvisioning(Tenant tenant, String email) {
        switch (registrationPolicyService.effectiveMode(tenant)) {
            case DISABLED:
                throw new AuthmaxException("Registration is disabled for this tenant",
                        "REGISTRATION_DISABLED", org.springframework.http.HttpStatus.FORBIDDEN);
            case DOMAIN_WHITELIST:
                if (!registrationPolicyService.matchesWhitelist(tenant, email)) {
                    throw new AuthmaxException("Email domain is not allowed for this tenant",
                            "EMAIL_DOMAIN_NOT_ALLOWED", org.springframework.http.HttpStatus.FORBIDDEN);
                }
                return null;
            case INVITE_ONLY:
                TenantInvitation pending = invitationService.findPending(tenant, email);
                if (pending == null) {
                    throw new AuthmaxException("An invitation is required to register for this tenant",
                            "INVITE_REQUIRED", org.springframework.http.HttpStatus.FORBIDDEN);
                }
                return pending;
            case OPEN:
            default:
                return null;
        }
    }

    private OAuthConnection saveConnection(OAuthProvider provider, Tenant tenant, User user,
                                           OAuthUserInfo userInfo, TokenResponse tokens) {
        OAuthConnection c = OAuthConnection.builder()
                .user(user)
                .provider(provider.getProviderName())
                .providerUserId(userInfo.providerUserId())
                .tenant(tenant)
                .email(userInfo.email())
                .accessToken(tokens.accessToken())
                .refreshToken(tokens.refreshToken())
                .expiresAt(tokens.expiresInSeconds() == null
                        ? null : LocalDateTime.now().plusSeconds(tokens.expiresInSeconds()))
                .build();
        return connectionRepository.save(c);
    }

    private User createUserFromOAuth(OAuthUserInfo info) {
        String email = info.email();
        if (email == null) {
            email = info.providerUserId() + "@oauth.local";
        }
        User u = User.builder()
                .email(email)
                .firstName(info.firstName())
                .lastName(info.lastName())
                // OAuth providers verify emails on their side; mark verified to skip the extra step.
                .emailVerified(info.email() != null)
                .isActive(true)
                .isDeleted(false)
                .build();
        return userRepository.save(u);
    }

    private TokenResponse exchangeCode(OAuthProvider provider, OAuthProviderAdapter adapter, String code) {
        String tokenUri = firstNonBlank(provider.getTokenUri(), adapter.defaultTokenUri());

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", buildCallbackUri(provider.getProviderName()));
        form.add("client_id", provider.getClientId());
        form.add("client_secret", provider.getClientSecret());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        ResponseEntity<String> resp;
        try {
            resp = restTemplate.exchange(tokenUri, HttpMethod.POST,
                    new HttpEntity<>(form, headers), String.class);
        } catch (Exception e) {
            throw new AuthmaxException("OAuth token exchange failed: " + e.getMessage(),
                    "OAUTH_TOKEN_EXCHANGE_FAILED", org.springframework.http.HttpStatus.BAD_GATEWAY);
        }
        try {
            JsonNode body = objectMapper.readTree(resp.getBody());
            String access = optString(body, "access_token");
            if (access == null) {
                throw new AuthmaxException("OAuth response missing access_token",
                        "OAUTH_BAD_RESPONSE", org.springframework.http.HttpStatus.BAD_GATEWAY);
            }
            Integer expiresIn = body.path("expires_in").isNumber() ? body.path("expires_in").asInt() : null;
            return new TokenResponse(access, optString(body, "refresh_token"), expiresIn);
        } catch (AuthmaxException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthmaxException("Malformed OAuth token response",
                    "OAUTH_BAD_RESPONSE", org.springframework.http.HttpStatus.BAD_GATEWAY);
        }
    }

    private OAuthUserInfo fetchUserInfo(OAuthProvider provider, OAuthProviderAdapter adapter, String accessToken) {
        String uri = firstNonBlank(provider.getUserInfoUri(), adapter.defaultUserInfoUri());
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        try {
            ResponseEntity<String> resp = restTemplate.exchange(uri, HttpMethod.GET,
                    new HttpEntity<>(headers), String.class);
            JsonNode body = objectMapper.readTree(resp.getBody());
            return adapter.parseUserInfo(body);
        } catch (Exception e) {
            throw new AuthmaxException("Failed to fetch OAuth user info: " + e.getMessage(),
                    "OAUTH_USERINFO_FAILED", org.springframework.http.HttpStatus.BAD_GATEWAY);
        }
    }

    public String buildCallbackUri(String providerName) {
        return oauthProperties.getCallbackBaseUrl()
                + "/api/v1/oauth2/callback/" + providerName.toLowerCase();
    }

    private String resolvePostLoginRedirect(String requested) {
        if (oauthProperties.isAllowDynamicRedirect()
                && requested != null && !requested.isBlank()) {
            return requested;
        }
        return oauthProperties.getDefaultPostLoginRedirect();
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }

    private static String optString(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? null : v.asText();
    }

    public record TokenResponse(String accessToken, String refreshToken, Integer expiresInSeconds) {}

    /** Result of /callback: tokens for the SPA plus the URL the browser should land on. */
    public record CallbackResult(AuthResponse auth, String postLoginRedirect) {
        public String buildRedirectUrl() {
            String fragment = "access_token=" + URLEncoder.encode(auth.getAccessToken(), StandardCharsets.UTF_8)
                    + "&refresh_token=" + URLEncoder.encode(auth.getRefreshToken(), StandardCharsets.UTF_8)
                    + "&expires_in=" + auth.getExpiresIn()
                    + "&token_type=" + URLEncoder.encode(auth.getTokenType(), StandardCharsets.UTF_8);
            String sep = postLoginRedirect.contains("#") ? "&" : "#";
            return postLoginRedirect + sep + fragment;
        }
    }
}
