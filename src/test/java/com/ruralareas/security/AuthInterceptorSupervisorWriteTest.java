package com.ruralareas.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class AuthInterceptorSupervisorWriteTest {

    private static final Method IS_SUPERVISOR_ALLOWED_REQUEST;

    static {
        try {
            IS_SUPERVISOR_ALLOWED_REQUEST = AuthInterceptor.class.getDeclaredMethod(
                "isSupervisorAllowedRequest", jakarta.servlet.http.HttpServletRequest.class);
            IS_SUPERVISOR_ALLOWED_REQUEST.setAccessible(true);
        } catch (NoSuchMethodException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    @Test
    void supervisorCanSubmitOrResubmitWorkLog() throws Exception {
        assertTrue(allowed(request("POST", "/api/worklog/submit")));
        assertTrue(allowed(request("POST", "/api/worklog/resubmit")));
    }

    @Test
    void supervisorCannotWriteOtherEndpoints() throws Exception {
        assertFalse(allowed(request("POST", "/api/worklog/review")));
        assertFalse(allowed(request("POST", "/api/supervisorNotice/issue")));
    }

    private static MockHttpServletRequest request(String method, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod(method);
        request.setRequestURI(uri);
        return request;
    }

    private static boolean allowed(MockHttpServletRequest request) throws Exception {
        return (boolean) IS_SUPERVISOR_ALLOWED_REQUEST.invoke(
            new AuthInterceptor(null, null, null), request);
    }
}
