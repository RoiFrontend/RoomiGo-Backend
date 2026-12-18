package com.roomix.api.dto.request;

import com.roomix.api.entity.enums.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * ID token («credential») que Google Identity Services entrega al navegador.
 * El rol solo se envía la primera vez, cuando la cuenta aún no existe.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GoogleLoginRequestDto {

    @NotBlank(message = "Falta el token de Google.")
    @Size(max = 4096, message = "El token de Google no es válido.")
    private String credential;

    private UserRole role;

    /** Datos opcionales que se envían solo al crear la cuenta (acceso vía Supabase). */
    @Size(max = 50, message = "El nombre es demasiado largo.")
    private String firstName;

    @Size(max = 50, message = "El apellido es demasiado largo.")
    private String lastName;

    @Pattern(regexp = PasswordRules.PHONE_PATTERN, message = PasswordRules.PHONE_MESSAGE)
    private String phone;
}
