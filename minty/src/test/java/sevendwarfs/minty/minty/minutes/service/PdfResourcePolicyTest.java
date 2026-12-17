package sevendwarfs.minty.minty.minutes.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PdfResourcePolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {"http://example.com/x.png", "https://example.com/x.css", "file:///etc/hosts",
            "ftp://example.com/x", "jar:file:/app.jar!/x", "data:image/png;base64,AAAA", "relative/path.png"})
    @DisplayName("http https file를 포함한 모든 주소를 풀지 않는다")
    void resolveURI_rejectsEverything(String uri) {
        // given & when
        String resolved = PdfResourcePolicy.RESOLVER.resolveURI(null, uri);
        String resolvedWithBase = PdfResourcePolicy.RESOLVER.resolveURI("http://example.com/", uri);

        // then
        assertThat(resolved).isNull();
        assertThat(resolvedWithBase).isNull();
    }
}
