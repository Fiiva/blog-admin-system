package com.neutec.blogadmin.dto.request;

import com.neutec.blogadmin.entity.ArticleStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleRequest {

    @NotBlank(message = "請輸入文章標題")
    @Size(max = 200, message = "文章標題不可超過 200 字元")
    private String title;

    @NotBlank(message = "請輸入文章內容")
    private String content;

    @Builder.Default
    private List<@NotBlank(message = "標籤不可為空白") @Size(max = 50, message = "單一標籤不可超過 50 字元") String> tags = new ArrayList<>();

    @NotNull(message = "請選擇發佈狀態（draft 或 published）")
    private ArticleStatus status;
}
