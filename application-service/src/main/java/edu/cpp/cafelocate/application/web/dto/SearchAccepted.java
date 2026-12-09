package edu.cpp.cafelocate.application.web.dto;

import java.util.UUID;

/** Returned only after the synchronous Observer confirms Kafka publication. */
public record SearchAccepted(UUID searchId) {}
