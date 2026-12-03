package com.portfolio.qainference.dto.rag;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentUploadTextRequest {

    @NotBlank(message = "title must not be blank")
    private String title;

    @Builder.Default
    private String category = "POLICY";

    @NotBlank(message = "content must not be blank")
    private String content;

    private String owner;
    private List<String> allowedRoles;
}
