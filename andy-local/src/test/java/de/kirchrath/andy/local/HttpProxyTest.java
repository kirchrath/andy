package de.kirchrath.andy.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.http.HttpServletRequest;

class HttpProxyTest {

    private static int port;
    private static HttpProxy proxy;

    @BeforeAll
    static void startService() throws Exception {
        port = LocalApplication.freePort();
        FixtureService.main(new String[] {"--server.port=" + port});
        proxy = new HttpProxy(new ServicePorts(Map.of("fixture", port)));
    }

    @Test
    void thatARequestShouldReachTheServiceWithQueryAndHeadersButWithoutOrigin() throws Exception {
        // given
        var request = new MockHttpServletRequest("GET", "/api/andy-fixture/things");
        request.setQueryString("a=1");
        request.addHeader("Authorization", "Bearer t0k");
        request.addHeader("Origin", "http://127.0.0.1:7090");
        var response = new MockHttpServletResponse();

        // when
        proxy.forward("fixture", "/things", request, response);

        // then
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getHeader("X-Fixture")).isEqualTo("yes");
        assertThat(response.getContentAsString()).startsWith("GET|/things?a=1|Bearer t0k|null|");
    }

    @Test
    void thatABodyShouldBeForwarded() throws Exception {
        // given
        var request = new MockHttpServletRequest("POST", "/api/andy-fixture/things");
        request.setContent("{\"name\":\"x\"}".getBytes());
        var response = new MockHttpServletResponse();

        // when
        proxy.forward("fixture", "/things", request, response);

        // then
        assertThat(response.getContentAsString()).contains("POST|/things|null|null|{\"name\":\"x\"}|");
    }

    @Test
    void thatTheBodyShouldBeFlushedWhileItIsPassedOnSoThatServerSentEventsArriveOneByOne() throws Exception {
        // given
        var request = new MockHttpServletRequest("GET", "/api/andy-fixture/things");
        var flushes = new java.util.concurrent.atomic.AtomicInteger();
        var out = new java.io.ByteArrayOutputStream();
        var response = mock(jakarta.servlet.http.HttpServletResponse.class);
        when(response.getOutputStream()).thenReturn(new jakarta.servlet.ServletOutputStream() {
            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(jakarta.servlet.WriteListener listener) {
            }

            @Override
            public void write(int b) {
                out.write(b);
            }

            @Override
            public void flush() {
                flushes.incrementAndGet();
            }
        });

        // when
        proxy.forward("fixture", "/things", request, response);

        // then
        assertThat(out.toString()).startsWith("GET|/things|");
        assertThat(flushes.get()).isPositive();
    }

    @Test
    void thatAChunkedBodyOfUnknownLengthShouldBeForwardedToo() throws Exception {
        // given
        var request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("PUT");
        when(request.getContentLengthLong()).thenReturn(-1L);
        when(request.getHeader("Transfer-Encoding")).thenReturn("chunked");
        when(request.getHeaderNames()).thenReturn(Collections.emptyEnumeration());
        when(request.getInputStream()).thenReturn(new FixtureStream("abc"));
        var response = new MockHttpServletResponse();

        // when
        proxy.forward("fixture", "/things", request, response);

        // then
        assertThat(response.getContentAsString()).contains("PUT|/things|null|null|abc|");
    }

    /** The body of a request as the servlet container hands it out. */
    private static final class FixtureStream extends jakarta.servlet.ServletInputStream {

        private final java.io.ByteArrayInputStream bytes;

        FixtureStream(String text) {
            bytes = new java.io.ByteArrayInputStream(text.getBytes());
        }

        @Override
        public int read() {
            return bytes.read();
        }

        @Override
        public boolean isFinished() {
            return bytes.available() == 0;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setReadListener(jakarta.servlet.ReadListener readListener) {
            throw new UnsupportedOperationException();
        }
    }

    @Test
    void thatAnUnknownServiceShouldNotBeFound() throws Exception {
        // given
        var response = new MockHttpServletResponse();

        // when
        proxy.forward("nope", "/x", new MockHttpServletRequest(), response);

        // then
        assertThat(response.getStatus()).isEqualTo(404);
    }

    @Test
    void thatAServiceThatHangsUpShouldResultIntoBadGateway() throws Exception {
        // given
        var response = new MockHttpServletResponse();

        // when
        proxy.forward("fixture", "/broken", new MockHttpServletRequest("GET", "/broken"), response);

        // then
        assertThat(response.getStatus()).isEqualTo(502);
    }

    @Test
    void thatAnInterruptedRequestShouldResultIntoBadGatewayAndKeepTheInterruption() throws Exception {
        // given
        var response = new MockHttpServletResponse();
        Thread.currentThread().interrupt();

        // when
        proxy.forward("fixture", "/things", new MockHttpServletRequest("GET", "/things"), response);

        // then
        assertThat(Thread.interrupted()).isTrue();
        assertThat(response.getStatus()).isEqualTo(502);
    }

    @Test
    void thatABodyThatCannotBeReadShouldResultIntoBadGateway() throws Exception {
        // given
        var request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getContentLengthLong()).thenReturn(5L);
        when(request.getHeaderNames()).thenReturn(Collections.emptyEnumeration());
        when(request.getInputStream()).thenThrow(new IOException("broken"));
        var response = new MockHttpServletResponse();

        // when
        proxy.forward("fixture", "/things", request, response);

        // then
        assertThat(response.getStatus()).isEqualTo(502);
    }
}
