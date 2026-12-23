package com.oldnewhome.agent.rag;
import com.oldnewhome.agent.config.AgentProperties;import org.springframework.context.annotation.Profile;import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.stereotype.Component;import jakarta.annotation.PostConstruct;import java.util.*;
@Component @Profile("pgvector") public class PgVectorStore implements VectorStore {
 private final JdbcTemplate jdbc;private final int dimensions;
 public PgVectorStore(JdbcTemplate j,AgentProperties p){jdbc=j;dimensions=p.embeddingDimensions();}
 @PostConstruct public void init(){jdbc.execute("CREATE EXTENSION IF NOT EXISTS vector");jdbc.execute("CREATE TABLE IF NOT EXISTS agent_knowledge (id BIGSERIAL PRIMARY KEY, document TEXT NOT NULL, title TEXT NOT NULL, content TEXT NOT NULL, embedding vector("+dimensions+"))");}
 public void add(KnowledgeChunk c,float[] v){jdbc.update("INSERT INTO agent_knowledge(document,title,content,embedding) VALUES(?,?,?,CAST(? AS vector))",c.document(),c.title(),c.text(),literal(v));}
 public List<KnowledgeChunk> search(float[] v,int k){return jdbc.query("SELECT document,title,content FROM agent_knowledge ORDER BY embedding <=> CAST(? AS vector) LIMIT ?",(rs,n)->new KnowledgeChunk(rs.getString(1),rs.getString(2),rs.getString(3)),literal(v),k);}
 private String literal(float[] v){StringJoiner j=new StringJoiner(",","[","]");for(float x:v)j.add(Float.toString(x));return j.toString();}public String type(){return "pgvector";}
}
