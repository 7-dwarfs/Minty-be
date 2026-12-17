package sevendwarfs.minty.minty.minutes.service;

import com.openhtmltopdf.extend.FSUriResolver;

/** 모든 외부 주소를 거절해 PDF 변환이 외부 자원을 읽지 못하게 한다. */
public final class PdfResourcePolicy {

    public static final FSUriResolver RESOLVER = new FSUriResolver() {
        @Override
        public String resolveURI(String baseUri, String uri) {
            return null;
        }
    };

    private PdfResourcePolicy() {
    }
}
