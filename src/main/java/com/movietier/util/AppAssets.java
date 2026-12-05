//20241476-김도훈-(2026-12-05)
package com.movietier.util;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * React 빌드가 만든 CSS 파일 이름(assets/app-해시.css)은 배포마다 바뀐다.
 * 서버가 시작할 때 index.html에서 그 주소를 읽어 application 속성 appCss로 두고,
 * 관리자 JSP는 ${applicationScope.appCss}로 같은 CSS를 쓴다.
 */
@WebListener
public class AppAssets implements ServletContextListener {

    public static final String CSS_ATTRIBUTE = "appCss";
    private static final Pattern CSS_HREF = Pattern.compile("href=\"(/assets/[^\"]+\\.css)\"");
    private static final Logger LOG = Logger.getLogger(AppAssets.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext context = event.getServletContext();
        String css = null;
        try (InputStream in = context.getResourceAsStream("/index.html")) {
            if (in != null) {
                css = cssPath(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            LOG.warning("index.html을 읽지 못했어요: " + e.getMessage());
        }
        if (css == null) {
            LOG.warning("index.html에서 CSS 주소를 찾지 못했어요. 관리자 화면에 테마가 빠집니다(React 빌드를 포함해 다시 패키징하세요)");
            css = "";
        }
        context.setAttribute(CSS_ATTRIBUTE, css);
    }

    /** index.html 본문에서 /assets/*.css 주소를 찾는다. 없으면 null */
    static String cssPath(String html) {
        Matcher m = CSS_HREF.matcher(html);
        return m.find() ? m.group(1) : null;
    }
}
