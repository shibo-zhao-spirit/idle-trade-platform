package com.oldnewhome.agent.api;
public record ApiEnvelope<T>(boolean success,T data,String error,String message) {
    public static <T> ApiEnvelope<T> ok(T data){return new ApiEnvelope<>(true,data,null,null);}
    public static ApiEnvelope<Void> fail(String e,String m){return new ApiEnvelope<>(false,null,e,m);}
}
