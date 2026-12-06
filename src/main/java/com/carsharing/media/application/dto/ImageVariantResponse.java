package com.carsharing.media.application.dto;

/**
 * One size of an image: {@code thumbnail}, {@code small}, {@code medium} or {@code large}, as WebP.
 */
public record ImageVariantResponse(String name, String url, int width, int height) {
}
