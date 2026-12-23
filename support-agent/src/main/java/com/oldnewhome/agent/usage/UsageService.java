package com.oldnewhome.agent.usage;
import org.springframework.stereotype.Service;import java.util.concurrent.atomic.LongAdder;import java.util.Map;
@Service public class UsageService {private final LongAdder requests=new LongAdder(),prompt=new LongAdder(),completion=new LongAdder();
 public void record(int p,int c){requests.increment();prompt.add(p);completion.add(c);}public Map<String,Object> snapshot(){return Map.of("requests",requests.sum(),"promptTokens",prompt.sum(),"completionTokens",completion.sum(),"mode","in-memory");}}
