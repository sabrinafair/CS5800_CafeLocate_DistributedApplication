package edu.cpp.cafelocate.application.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.util.HtmlUtils;

/** Existing HTML routes with authoritative session state; not an additional REST API. */
@Controller
public class FrontendPageController {
    private final String template, discoveryOrigin, tileUrl, provider;
    public FrontendPageController(@Value("${cafelocate.frontend.discovery-origin:http://localhost:8081}") String discoveryOrigin,
                                  @Value("${cafelocate.frontend.tile-url}") String tileUrl,
                                  @Value("${cafelocate.provider:overpass}") String provider) throws IOException {
        try (var input = new ClassPathResource("pages/frontend.html").getInputStream()) {
            template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        this.discoveryOrigin = discoveryOrigin;
        this.tileUrl = tileUrl;
        this.provider = provider;
    }
    @GetMapping(value = {"/", "/index.html", "/map.html", "/search.html", "/cafe-details.html", "/login.html", "/register.html"}, produces = "text/html;charset=UTF-8")
    public ResponseEntity<String> page(Principal principal) {
        String html = template.replace("@@CAFE_PROVIDER@@", HtmlUtils.htmlEscape(provider))
                .replace("@@DISCOVERY_ORIGIN@@", HtmlUtils.htmlEscape(discoveryOrigin))
                .replace("@@TILE_URL@@", HtmlUtils.htmlEscape(tileUrl))
                .replace("@@SESSION_USERNAME@@", HtmlUtils.htmlEscape(principal == null ? "" : principal.getName()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(new MediaType("text", "html", StandardCharsets.UTF_8)).body(html);
    }
}
