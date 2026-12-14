package com.oldnewhome.agent.rag;

import org.springframework.stereotype.Component;
import java.util.Locale;

@Component
public class LocalNgramEmbeddingProvider implements EmbeddingProvider {
    private final int dimensions;
    public LocalNgramEmbeddingProvider(com.oldnewhome.agent.config.AgentProperties p) {
        this.dimensions = Math.max(32, p.embeddingDimensions());
    }
    @Override public float[] embed(String text) {
        float[] v = new float[dimensions];
        String s = (" " + text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ") + " ");
        for (int n=1;n<=3;n++) for(int i=0;i+n<=s.length();i++) {
            String gram=s.substring(i,i+n);
            int h=gram.hashCode(); int ix=Math.floorMod(h, dimensions);
            v[ix] += ((h & 0x40000000) == 0 ? 1f : -1f) / n;
        }
        float norm=0; for(float x:v) norm+=x*x;
        if(norm>0) { norm=(float)Math.sqrt(norm); for(int i=0;i<v.length;i++) v[i]/=norm; }
        return v;
    }
}
