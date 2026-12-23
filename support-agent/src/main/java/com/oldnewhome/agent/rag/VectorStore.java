package com.oldnewhome.agent.rag;

import java.util.List;

public interface VectorStore {
    void add(KnowledgeChunk chunk, float[] vector);
    List<KnowledgeChunk> search(float[] vector, int topK);
    String type();
}
