package com.carsharing.hosts.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param phoneNumber in international format, for example {@code +38970123456} */
public record RequestPhoneCodeRequest(@NotBlank @Size(max = 20) String phoneNumber) {
}
