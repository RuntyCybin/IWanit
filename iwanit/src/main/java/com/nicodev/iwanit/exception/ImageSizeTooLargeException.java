package com.nicodev.iwanit.exception;

public class ImageSizeTooLargeException extends RuntimeException {

  public ImageSizeTooLargeException() {
    super("The image size exceeds the maximum allowed limit of 1MB.");
  }

}
