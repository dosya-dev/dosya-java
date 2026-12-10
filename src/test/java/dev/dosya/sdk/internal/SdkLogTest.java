package dev.dosya.sdk.internal;

import dev.dosya.sdk.DosyaClientOptions;
import dev.dosya.sdk.DosyaInterceptor;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class SdkLogTest {

    @Test
    void redactMasksTheUnlockTokenAndOtherGrants() {
        assertThat(SdkLog.redact("https://api.dosya.dev/api/files/f1/raw?ut=TOKEN-CANARY-12345"))
                .isEqualTo("https://api.dosya.dev/api/files/f1/raw?ut=***");
        assertThat(SdkLog.redact("https://x/a?version=2&ut=abc&dl=1"))
                .isEqualTo("https://x/a?version=2&ut=***&dl=1");
        assertThat(SdkLog.redact("https://s3/b/o?X-Amz-Signature=sig&X-Amz-Credential=cred&X-Amz-Expires=300&upload_token=t"))
                .isEqualTo("https://s3/b/o?X-Amz-Signature=***&X-Amz-Credential=***&X-Amz-Expires=300&upload_token=***");
        assertThat(SdkLog.redact("https://x/a?page=2&utm=1")).isEqualTo("https://x/a?page=2&utm=1");
        assertThat(SdkLog.redact("https://x/a")).isEqualTo("https://x/a");
    }

    @Test
    void theDebugCallbackAndInterceptorNeverSeeTheUnlockToken() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.start();
            server.enqueue(new MockResponse().setResponseCode(503).setHeader("Retry-After", "0"));
            server.enqueue(new MockResponse().setResponseCode(200).setBody("bytes"));
            List<String> seen = Collections.synchronizedList(new ArrayList<>());
            DosyaClientOptions options = new DosyaClientOptions("dos_test_key")
                    .baseUrl("http://localhost:" + server.getPort())
                    .maxRetries(1).baseDelay(1).maxDelay(50)
                    .debug(seen::add)
                    .interceptor(new DosyaInterceptor() {
                        @Override public void beforeRequest(String method, String url) { seen.add(url); }
                        @Override public void afterResponse(String method, String url, int status, String id, long ms) { seen.add(url); }
                    });

            new dev.dosya.sdk.resource.DownloadResource(new DosyaHttpClient(options))
                    .raw("f1", new dev.dosya.sdk.model.DownloadOptions().unlockToken("TOKEN-CANARY-12345"))
                    .body().close();

            // The request itself still carries the real token.
            assertThat(server.takeRequest(5, TimeUnit.SECONDS).getRequestUrl().queryParameter("ut")).isEqualTo("TOKEN-CANARY-12345");
            assertThat(seen).isNotEmpty().noneMatch(s -> s.contains("TOKEN-CANARY"));
            assertThat(seen).anyMatch(s -> s.contains("ut=***"));
        }
    }

    /**
     * slf4j-api is an optional dependency, so an application without it must still be able to
     * build a client. Runs a child JVM whose classpath has the SDK and Gson but no SLF4J.
     */
    @Test
    void theClientStartsWithoutSlf4jOnTheClasspath() throws Exception {
        String cp = java.util.Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator))
                .filter(e -> !e.contains("slf4j"))
                .collect(Collectors.joining(File.pathSeparator));
        String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        Process p = new ProcessBuilder(java, "-cp", cp, NoSlf4jProbe.class.getName())
                .redirectErrorStream(true).start();
        assertThat(p.waitFor(60, TimeUnit.SECONDS)).isTrue();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(out).contains("slf4j=absent").contains("client=ok").doesNotContain("NoClassDefFoundError");
        assertThat(p.exitValue()).as(out).isZero();
    }
}
