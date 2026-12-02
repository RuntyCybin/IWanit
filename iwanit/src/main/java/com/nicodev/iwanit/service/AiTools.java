package com.nicodev.iwanit.service;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class AiTools {

  @Tool(description = "Comprueba si la dirección es correcta")
  public String checkAddress(
      @ToolParam(description = "La dirección") String address) {

    return address;
  }
}
