//20241476-김도훈-(2026-12-05)
package com.movietier.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** index.html에서 관리자 JSP가 쓸 CSS 주소를 찾는다 */
class AppAssetsTest {

    @Test
    void 빌드된_index_html에서_해시_붙은_CSS_주소를_찾는다() {
        String html = "<script type=\"module\" crossorigin src=\"/assets/index-Bb-Hv0fJ.js\"></script>\n"
                + "<link rel=\"stylesheet\" crossorigin href=\"/assets/app-D3x_9kQa.css\">";
        assertEquals("/assets/app-D3x_9kQa.css", AppAssets.cssPath(html));
    }

    @Test
    void CSS가_없으면_null() {
        assertNull(AppAssets.cssPath("<link rel=\"icon\" href=\"/favicon.svg\">"));
    }
}
