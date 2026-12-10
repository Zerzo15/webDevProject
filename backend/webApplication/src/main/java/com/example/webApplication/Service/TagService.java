package com.example.webApplication.Service;

import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.TagRequest;
import com.example.webApplication.Dto.TagResponse;
import com.example.webApplication.Entity.Tag;
import com.example.webApplication.Exception.CatalogConflictException;
import com.example.webApplication.Exception.InvalidCatalogRequestException;
import com.example.webApplication.Repository.TagRepo;

/** Minimal tag API needed by the product screens. */
@Service
public class TagService {

    private static final java.util.regex.Pattern SLUG_PATTERN =
        java.util.regex.Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final int MAX_SLUG_LENGTH = 120;

    private final TagRepo tagRepo;

    public TagService(TagRepo tagRepo) {
        this.tagRepo = tagRepo;
    }

    @Transactional(readOnly = true)
    public List<TagResponse> list(String keyword) {
        String normalized = keyword == null ? null : keyword.trim().toLowerCase(Locale.ROOT);
        return tagRepo.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
            .filter(tag -> normalized == null || normalized.isEmpty()
                || tag.getName().toLowerCase(Locale.ROOT).contains(normalized)
                || tag.getSlug().toLowerCase(Locale.ROOT).contains(normalized))
            .map(tag -> new TagResponse(tag.getId(), tag.getName(), tag.getSlug()))
            .toList();
    }

    @Transactional
    public TagResponse create(TagRequest request) {
        String name = request == null ? null : normalize(request.name());
        if (name == null) {
            throw new InvalidCatalogRequestException(
                "Tag name is required",
                java.util.Map.of("name", "Tag name is required"));
        }
        if (name.length() > 100) {
            throw new InvalidCatalogRequestException(
                "Tag name is too long",
                java.util.Map.of("name", "Tag name must be at most 100 characters"));
        }

        String rawSlug = request == null ? null : request.slug();
        String slug = rawSlug == null || rawSlug.isBlank()
            ? CategoryService.slugify(name)
            : rawSlug.trim().toLowerCase(Locale.ROOT);
        if (slug == null) {
            throw new InvalidCatalogRequestException(
                "Tag slug is required",
                java.util.Map.of("slug", "A slug is required"));
        }
        if (slug.length() > MAX_SLUG_LENGTH || !SLUG_PATTERN.matcher(slug).matches()) {
            throw new InvalidCatalogRequestException(
                "Tag slug is invalid",
                java.util.Map.of("slug", "Slug must use lowercase letters, digits and single hyphens, "
                    + "up to " + MAX_SLUG_LENGTH + " characters"));
        }
        if (tagRepo.existsByNameIgnoreCase(name) || tagRepo.existsBySlugIgnoreCase(slug)) {
            throw new CatalogConflictException("A tag with this name or slug already exists");
        }

        Tag tag = new Tag();
        tag.setName(name);
        tag.setSlug(slug);
        try {
            Tag saved = tagRepo.saveAndFlush(tag);
            return new TagResponse(saved.getId(), saved.getName(), saved.getSlug());
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogConflictException("A tag with this name or slug already exists");
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
