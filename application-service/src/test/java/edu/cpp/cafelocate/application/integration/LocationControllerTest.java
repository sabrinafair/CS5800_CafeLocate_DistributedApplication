package edu.cpp.cafelocate.application.integration;

import edu.cpp.cafelocate.application.application.CityAutocompleteService;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.infrastructure.config.SecurityConfig;
import edu.cpp.cafelocate.application.web.LocationController;
import edu.cpp.cafelocate.application.web.dto.CitySuggestion;
import edu.cpp.cafelocate.shared.model.GeoPoint;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;

@WebMvcTest(LocationController.class)
@Import(SecurityConfig.class)
class LocationControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CityAutocompleteService cities;
    @Test void anonymousLookupReturnsOnlySuggestionFields() throws Exception {
        when(cities.suggest("Pomona")).thenReturn(List.of(new CitySuggestion("Pomona","California","United States",new GeoPoint(34.055,-117.75))));
        mvc.perform(get("/api/locations/autocomplete").param("q","  Pomona  ")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control",containsString("no-store")))
                .andExpect(jsonPath("$[0].city").value("Pomona")).andExpect(jsonPath("$[0].state").value("California"))
                .andExpect(jsonPath("$[0].country").value("United States")).andExpect(jsonPath("$[0].location.latitude").value(34.055))
                .andExpect(jsonPath("$[0].apiKey").doesNotExist());
        verify(cities).suggest("Pomona");
    }
    @Test void shortAndOversizedQueriesDoNotCallUpstream() throws Exception {
        mvc.perform(get("/api/locations/autocomplete").param("q","P")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/locations/autocomplete").param("q","a".repeat(121))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_LOCATION_QUERY"));
        verifyNoInteractions(cities);
    }
    @Test void outageIsGracefulAndSanitized() throws Exception {
        when(cities.suggest("Pomona")).thenThrow(new UpstreamUnavailableException("secret upstream response"));
        mvc.perform(get("/api/locations/autocomplete").param("q","Pomona")).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AUTOCOMPLETE_UNAVAILABLE"))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("secret upstream response"))));
    }
}
