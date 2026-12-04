package com.example.eshop.ai.service;

import com.example.eshop.ai.seed.AiTrainingSeedData;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.Pattern;

/** Search public code-generated demonstrations, never arbitrary draft/customer records. */
@Service
public class AiSeedReferenceService {
    private static final Pattern WORDS = Pattern.compile("[a-z0-9]+|[\\u1780-\\u17ff]+");
    private static final Set<String> STOP = Set.of("i","a","an","the","is","are","to","for","of","my","me","please","help","can","you","what","how","do","it","in","on","and","with","about");
    private record Document(String prompt, String response, String language, Set<String> tokens) {}
    private record Index(List<Document> documents, Map<String,List<Integer>> postings) {}
    private final boolean enabled;
    private final MeterRegistry metrics;
    private volatile Index index;

    public AiSeedReferenceService(@Value("${ai.training.seed-reference.enabled:true}") boolean enabled, MeterRegistry metrics) {
        this.enabled=enabled; this.metrics=metrics;
    }

    public List<Map<String,String>> retrieve(String question, String language) {
        if (!enabled || question == null || question.isBlank()) return List.of();
        metrics.counter("ai.seed.references.queries").increment();
        var query=tokens(question.substring(0,Math.min(1000,question.length())));
        if(query.isEmpty()) return List.of();
        String lang=question.codePoints().anyMatch(c->c>=0x1780&&c<=0x17ff)||"km".equals(language)?"km":"en";
        var data=index();
        Map<Integer,Double> scores=new HashMap<>();
        for(String term:query) {
            var matches=data.postings().getOrDefault(term,List.of());
            double weight=Math.log(1.0+data.documents().size()/(1.0+matches.size()));
            for(int id:matches) if(data.documents().get(id).language().equals(lang)) scores.merge(id,weight,Double::sum);
        }
        var ranked=scores.entrySet().stream().sorted(Map.Entry.<Integer,Double>comparingByValue().reversed().thenComparingInt(Map.Entry::getKey)).toList();
        List<Map<String,String>> found=new ArrayList<>(); Set<String> answers=new HashSet<>();
        for(var match:ranked) {
            var doc=data.documents().get(match.getKey());
            long overlap=query.stream().filter(doc.tokens()::contains).count();
            if(overlap < Math.min(lang.equals("km")?3:2,query.size()) || !answers.add(doc.response())) continue;
            found.add(Map.of("prompt",doc.prompt(),"response",doc.response(),"source","synthetic_seed"));
            if(found.size()==3) break;
        }
        metrics.counter("ai.seed.references.matches").increment(found.size());
        return List.copyOf(found);
    }

    private Index index() {
        if(index==null) synchronized(this) { if(index==null) {
            List<Document> docs=new ArrayList<>(); Map<String,List<Integer>> postings=new HashMap<>(); Set<String> seen=new HashSet<>();
            // Context/style expansion creates 100m records but no additional answer knowledge.
            // Index unique response/product questions from the canonical 100k base only.
            for(var row : AiTrainingSeedData.referenceExamples()) {
                String prompt=row.prompt().replaceFirst("^[^:៖]*[:៖]\\s*", "");
                if(!seen.add(row.language()+"\n"+prompt+"\n"+row.response())) continue;
                var terms=tokens(prompt); int id=docs.size(); docs.add(new Document(prompt,row.response(),row.language(),terms));
                for(String term:terms) postings.computeIfAbsent(term,key->new ArrayList<>()).add(id);
            }
            index=new Index(List.copyOf(docs),postings);
        }}
        return index;
    }

    private static Set<String> tokens(String value) {
        Set<String> result=new HashSet<>(); var matcher=WORDS.matcher(value.toLowerCase(Locale.ROOT));
        while(matcher.find()) {
            String word=matcher.group();
            if(word.charAt(0)>=0x1780) {
                int[] chars=word.codePoints().toArray();
                for(int i=0;i+3<=chars.length;i++) result.add(new String(chars,i,3));
            } else if(!STOP.contains(word)) result.add(word.endsWith("s")&&word.length()>4?word.substring(0,word.length()-1):word);
        }
        return Set.copyOf(result);
    }
}
