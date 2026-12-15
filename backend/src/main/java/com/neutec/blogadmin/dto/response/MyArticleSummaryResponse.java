package com.neutec.blogadmin.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MyArticleSummaryResponse {

    private long total;
    private long published;
    private long draft;
    private long takedown;
}
