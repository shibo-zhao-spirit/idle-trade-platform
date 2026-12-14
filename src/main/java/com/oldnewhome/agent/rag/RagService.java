package com.oldnewhome.agent.rag;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

@Service
public class RagService {
    private final EmbeddingProvider embedding; private final VectorStore store;
    private volatile int count;
    public RagService(EmbeddingProvider e,VectorStore s){embedding=e;store=s;}
    @PostConstruct public void load() {
        try {
            Resource[] files=new PathMatchingResourcePatternResolver().getResources("classpath:knowledge/*.md");
            Pattern heading=Pattern.compile("(?m)^##\\s+(.+)$");
            for(Resource r:files){ String body=new String(r.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
                String document=r.getFilename(); Matcher m=heading.matcher(body);
                List<Integer> starts=new ArrayList<>(); List<String> titles=new ArrayList<>();
                while(m.find()){starts.add(m.start());titles.add(m.group(1).trim());}
                for(int i=0;i<starts.size();i++){int end=i+1<starts.size()?starts.get(i+1):body.length();
                    String text=body.substring(starts.get(i),end).trim(); KnowledgeChunk c=new KnowledgeChunk(document,titles.get(i),text);store.add(c,embedding.embed(text));count++;}
            }
        } catch(Exception e){throw new IllegalStateException("Cannot load knowledge documents",e);}
    }
    public List<KnowledgeChunk> search(String query,int k){return store.search(embedding.embed(query),k);}
    public int count(){return count;} public String storeType(){return store.type();}
}
