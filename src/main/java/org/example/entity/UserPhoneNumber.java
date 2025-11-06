package org.example.entity;
import lombok.*;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(of = "chatId")
public class UserPhoneNumber {
    private Long chatId;
    private String firstName;
    private String phoneNumber;
}
