package edu.cpp.cafelocate.application.integration;

import edu.cpp.cafelocate.application.web.FrontendPageController;
import edu.cpp.cafelocate.application.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Existing page routes bootstrap CSRF and expose only a safely escaped session principal. */
@WebMvcTest(FrontendPageController.class)
@Import(SecurityConfig.class)
class FrontendPageControllerTest {
    @Autowired MockMvc mvc;
    @Test void anonymousPagesAreAvailableAndNotCached() throws Exception {
        for (String path : new String[]{"/", "/index.html", "/map.html", "/search.html", "/cafe-details.html", "/login.html", "/register.html"}) {
            mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(content().string(containsString("name=\"session-username\" content=\"\"")))
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(content().string(containsString("href=\"/favicon.svg\"")))
                .andExpect(content().string(containsString("id=\"city-input\"")));
        }
    }
    @Test void authenticatedPageEscapesPrincipal() throws Exception {
        mvc.perform(get("/index.html").with(user("a\"<b>")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("content=\"a&quot;&lt;b&gt;\"")));
    }
    @Test void browserAssetsArePublic() throws Exception {
        mvc.perform(get("/css/styles.css")).andExpect(status().isOk());
        mvc.perform(get("/js/app.js")).andExpect(status().isOk());
        mvc.perform(get("/js/autocomplete.js")).andExpect(status().isOk());
        mvc.perform(get("/favicon.svg")).andExpect(status().isOk()).andExpect(content().string(containsString("#3E3C6E")));
    }
}
