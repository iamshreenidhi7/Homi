package com.homi.recipes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import com.homi.common.error.HomiException;
import com.homi.recipes.application.RecipeViews.RecipeDetail;
import com.homi.wardrobe.application.ImageStorage.StoredImage;
import com.homi.wardrobe.application.PhotoStorage;

import org.junit.jupiter.api.Test;

/** PRD INT-02: what happens to the recipe and the stored photo when something fails. */
class RecipePhotoServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    private final UUID household = UUID.randomUUID();
    private final UUID user = UUID.randomUUID();
    private final UUID recipe = UUID.randomUUID();
    private final byte[] bytes = {1};
    private final RecipeService recipes = mock(RecipeService.class);
    private final PhotoStorage photos = mock(PhotoStorage.class);
    private final RecipePhotoService service = new RecipePhotoService(recipes, photos);

    @Test
    void aFailedUploadLeavesTheRecipeUnchanged() {
        RecipeDetail unchanged = new RecipeDetail(null, null, null, 2, null, null, user, true, 0,
                null, null);
        when(photos.storeRecipePhoto(household, recipe, bytes)).thenReturn(Optional.empty());
        when(recipes.detail(household, user, false, recipe, null, TODAY)).thenReturn(unchanged);

        RecipePhotoService.PhotoResult result = service.upload(household, user, false, recipe, bytes, TODAY);

        assertThat(result.uploadFailed()).isTrue();
        assertThat(result.recipe()).isSameAs(unchanged);
        verify(recipes, never()).attachPhoto(any(), any(), any(Boolean.class), any(), any(), any());
    }

    @Test
    void aPhotoThatCannotBeSavedIsDeletedAgain() {
        StoredImage stored = new StoredImage("id-1", "/dev-images/id-1");
        when(photos.storeRecipePhoto(household, recipe, bytes)).thenReturn(Optional.of(stored));
        when(recipes.attachPhoto(household, user, false, recipe, stored, TODAY))
                .thenThrow(HomiException.notFound("Recipe"));

        assertThatThrownBy(() -> service.upload(household, user, false, recipe, bytes, TODAY))
                .isInstanceOf(HomiException.class);

        verify(photos).delete("id-1");
    }
}
