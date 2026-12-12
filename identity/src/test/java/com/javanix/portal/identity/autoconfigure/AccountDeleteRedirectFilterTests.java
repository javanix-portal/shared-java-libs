package com.javanix.portal.identity.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class AccountDeleteRedirectFilterTests {

    private static MockHttpServletResponse run(String issuer, String method, String path, MockFilterChain chain)
            throws Exception {
        var response = new MockHttpServletResponse();
        new AccountDeleteRedirectFilter(issuer).doFilter(new MockHttpServletRequest(method, path), response, chain);
        return response;
    }

    @ParameterizedTest
    @CsvSource({"https://idp.example.com", "https://idp.example.com/", "https://idp.example.com//"})
    void redirectsToTheIssuerWithOrWithoutATrailingSlash(String issuer) throws Exception {
        var response = run(issuer, "GET", "/account/delete", new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getHeader("Location")).isEqualTo("https://idp.example.com/account/delete");
    }

    @Test
    void keepsAPathOfTheIssuer() throws Exception {
        var response = run("http://localhost:9000/idp/", "GET", "/account/delete", new MockFilterChain());
        assertThat(response.getHeader("Location")).isEqualTo("http://localhost:9000/idp/account/delete");
    }

    @Test
    void ignoresInputAndOtherMethodsAndPaths() throws Exception {
        var request = new MockHttpServletRequest("GET", "/account/delete");
        request.setParameter("next", "https://evil.example.com");
        request.addHeader("Host", "evil.example.com");
        var response = new MockHttpServletResponse();
        new AccountDeleteRedirectFilter("https://idp.example.com").doFilter(request, response, new MockFilterChain());
        assertThat(response.getHeader("Location")).isEqualTo("https://idp.example.com/account/delete");

        for (var other : new String[][] {{"POST", "/account/delete"}, {"PUT", "/account/delete"}, {"GET", "/account/delete/x"},
                {"GET", "/account"}}) {
            var chain = new MockFilterChain();
            var res = run("https://idp.example.com", other[0], other[1], chain);
            assertThat(chain.getRequest()).as("%s %s passes on", other[0], other[1]).isNotNull();
            assertThat(res.getHeader("Location")).isNull();
        }
    }
}
