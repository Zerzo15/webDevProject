package com.example.webApplication.Dto;

import java.util.List;

/** Image ids in the desired display order. */
public record ReorderImagesRequest(List<Long> imageIds) {
}
