package com.portfolio.qainference.dto.rag;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RagQueryRequest {

    @NotBlank(message = "question must not be blank")
    private String question;

    @Builder.Default
    @Min(1)
    @Max(10)
    private int topK = 3;
}
