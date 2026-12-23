package com.oldnewhome.agent.rag;
import com.fasterxml.jackson.databind.JsonNode;import com.oldnewhome.agent.api.ApiException;import com.oldnewhome.agent.config.AgentProperties;
import org.springframework.context.annotation.Profile;import org.springframework.http.*;import org.springframework.stereotype.Component;import org.springframework.web.client.RestClient;
@Component @Profile("llm-embeddings") public class OpenAiEmbeddingProvider implements EmbeddingProvider {
 private final AgentProperties p;private final RestClient client;
 public OpenAiEmbeddingProvider(AgentProperties p){this.p=p;client=RestClient.builder().baseUrl(p.llmBaseUrl()).build();}
 public float[] embed(String text){try{JsonNode r=client.post().uri("/embeddings").header(HttpHeaders.AUTHORIZATION,"Bearer "+p.llmApiKey()).contentType(MediaType.APPLICATION_JSON).body(java.util.Map.of("model",p.llmModel(),"input",text)).retrieve().body(JsonNode.class);JsonNode a=r.path("data").path(0).path("embedding");float[] v=new float[a.size()];for(int i=0;i<v.length;i++)v[i]=(float)a.get(i).asDouble();return v;}catch(Exception ex){throw new ApiException("EMBEDDING_UNAVAILABLE","向量模型暂时不可用",HttpStatus.BAD_GATEWAY);}}
}
