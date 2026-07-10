package ru.hbb.authmax.service.avatar;

/** Result of avatar processing: the final bytes plus their content-type and file extension. */
public record ProcessedImage(byte[] bytes, String contentType, String extension) {}
