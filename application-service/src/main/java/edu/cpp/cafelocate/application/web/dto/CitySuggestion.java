package edu.cpp.cafelocate.application.web.dto;

import edu.cpp.cafelocate.shared.model.GeoPoint;

/** Only display fields and coordinates cross the browser boundary. */
public record CitySuggestion(String city, String state, String country, GeoPoint location) {}
