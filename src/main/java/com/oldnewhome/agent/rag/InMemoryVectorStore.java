package com.oldnewhome.agent.rag;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
@Profile("!pgvector")
public class InMemoryVectorStore implements VectorStore {
    private record Entry(KnowledgeChunk chunk,float[] vector) { }
    private final List<Entry> entries=new CopyOnWriteArrayList<>();
    @Override public void add(KnowledgeChunk c,float[] v) { entries.add(new Entry(c,v.clone())); }
    @Override public List<KnowledgeChunk> search(float[] q,int k) {
        return entries.stream().map(e->Map.entry(e.chunk(),cosine(q,e.vector())))
          .sorted(Map.Entry.<KnowledgeChunk,Float>comparingByValue().reversed()).limit(k)
          .map(Map.Entry::getKey).toList();
    }
    private float cosine(float[] a,float[] b){ if(a.length!=b.length)return 0; float s=0; for(int i=0;i<a.length;i++)s+=a[i]*b[i]; return s; }
    @Override public String type(){return "memory";}
}
