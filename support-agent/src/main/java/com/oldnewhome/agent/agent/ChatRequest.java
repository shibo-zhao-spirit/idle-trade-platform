package com.oldnewhome.agent.agent;
import jakarta.validation.constraints.*;
public record ChatRequest(String sessionId,@NotBlank @Size(max=2000) String message,String scene) { public ChatRequest(String sessionId,String message){this(sessionId,message,null);} }
