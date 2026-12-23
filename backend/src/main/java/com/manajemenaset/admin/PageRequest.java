package com.manajemenaset.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record PageRequest(@Min(1) @Max(100) Integer limit, @Min(0) Integer offset,
                          @Size(max = 255) String search) {
    public PageRequest {
        if (limit == null) limit = 10;
        if (offset == null) offset = 0;
        search = search == null ? "" : search.strip();
    }
}
