package com.dms.auth.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class UpdateUserRequest {

    @Size(min = 2, max = 100)
    private String firstName;

    @Size(min = 2, max = 100)
    private String lastName;

    @Pattern(regexp = "^\\+?[1-9]\\d{7,14}$", message = "Invalid phone number")
    private String phone;

    private String profilePhotoUrl;

    @Pattern(regexp = "^(EN|AR)$", message = "Language must be EN or AR")
    private String preferredLanguage;
}
