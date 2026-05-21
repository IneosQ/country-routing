package com.example.routing.controller;

import com.example.routing.service.CountryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RoutingController.class)
class RoutingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CountryService countryService;

    @Test
    void returns200WithRouteWhenPathExists() throws Exception {
        when(countryService.findRoute("CZE", "ITA"))
                .thenReturn(Optional.of(List.of("CZE", "AUT", "ITA")));

        mockMvc.perform(get("/routing/CZE/ITA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.route[0]").value("CZE"))
                .andExpect(jsonPath("$.route[1]").value("AUT"))
                .andExpect(jsonPath("$.route[2]").value("ITA"));
    }

    @Test
    void returns400WhenNoLandRoute() throws Exception {
        when(countryService.findRoute("CZE", "USA")).thenReturn(Optional.empty());

        mockMvc.perform(get("/routing/CZE/USA"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void normalizesLowercaseInputToUppercase() throws Exception {
        when(countryService.findRoute("CZE", "ITA"))
                .thenReturn(Optional.of(List.of("CZE", "AUT", "ITA")));

        mockMvc.perform(get("/routing/cze/ita"))
                .andExpect(status().isOk());
    }

    @Test
    void returns400ForUnknownCountryCode() throws Exception {
        when(countryService.findRoute("CZE", "XYZ")).thenReturn(Optional.empty());

        mockMvc.perform(get("/routing/CZE/XYZ"))
                .andExpect(status().isBadRequest());
    }
}
