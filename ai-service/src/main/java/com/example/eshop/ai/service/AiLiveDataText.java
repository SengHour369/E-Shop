package com.example.eshop.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;

/** Formats only grounded, non-contact business fields. Never infers a missing value. */
final class AiLiveDataText {
    private static final Set<String> FIELDS = Set.of("verified","refundId","returnId","processedAt","read","sku","toolName","transactionId","paymentMethod","id","name","description","brand","category","productCode","skuCode","price","basePrice","effectivePrice","currency","available","quantity","stock_qty","available_qty","status","orderNumber","orderId","totalAmount","amount","paymentDate","orderDate","username","title","message","isRead","page","size","totalElements","totalPages","refundAmount","reason","type","value","unitPrice","totalPrice","productSkuId","httpStatus","errorCode","roles","permissions");
    static String summarize(JsonNode data, boolean khmer) {
        JsonNode products = data.isArray() ? data : data.path("content");
        if (products.isArray() && !products.isEmpty() && products.get(0).has("skus")) return products(products,data,khmer);
        var rows = new ArrayList<String>();
        visit(data, "", rows, 0, khmer);
        if (rows.isEmpty()) return khmer ? "មិនមានទិន្នន័យដែលត្រូវគ្នាទេ។" : "No matching records were returned.";
        return (khmer ? "ទិន្នន័យបច្ចុប្បន្នពី E-Shop៖\n" : "Current E-Shop data:\n") + String.join("\n", rows);
    }
    private static String products(JsonNode products, JsonNode envelope, boolean khmer) {
        var lines = new ArrayList<String>();
        lines.add(khmer ? "នេះជាផលិតផលដែលមានក្នុង E-Shop៖" : "Here are the products currently listed in E-Shop:");
        if (envelope.has("totalElements")) lines.add((khmer ? "សរុប៖ " : "Total: ")+envelope.path("totalElements").asText()+ (khmer ? " · ទំព័រ " : " · Page ")+envelope.path("page").asText()+"/"+envelope.path("totalPages").asText());
        for (var product : products) {
            java.math.BigDecimal minimum = null; Long stock = null;
            for (var sku : product.path("skus")) {
                var price = sku.hasNonNull("effectivePrice") ? sku.path("effectivePrice") : sku.path("basePrice");
                if (price.isNumber() && (minimum == null || price.decimalValue().compareTo(minimum)<0)) minimum=price.decimalValue();
                if (sku.path("available").isIntegralNumber()) stock = (stock == null ? 0 : stock) + sku.path("available").asLong();
            }
            String line = product.path("name").asText();
            if (minimum != null) line += (khmer ? " — តម្លៃចាប់ពី " : " — from ")+minimum.stripTrailingZeros().toPlainString()+" "+product.path("currency").asText("");
            if (stock != null) line += (khmer ? " · ស្តុកសរុប " : " · total available ")+stock;
            lines.add(line);
            if (product.hasNonNull("description")) {
                String description=product.path("description").asText();
                lines.add(description.substring(0,Math.min(300,description.length()))+(description.length()>300 ? "…" : ""));
            }
        }
        return String.join("\n",lines);
    }
    private static String label(String key, boolean khmer) {
        if (khmer) {
            var translations=Map.ofEntries(Map.entry("verified","ការផ្ទៀងផ្ទាត់ការទូទាត់"),Map.entry("name","ឈ្មោះ"),Map.entry("description","ការពិពណ៌នា"),Map.entry("status","ស្ថានភាព"),Map.entry("orderNumber","លេខការបញ្ជាទិញ"),Map.entry("totalAmount","តម្លៃសរុប"),Map.entry("amount","ចំនួនទឹកប្រាក់"),Map.entry("quantity","ចំនួន"),Map.entry("available","ស្តុកដែលមាន"),Map.entry("basePrice","តម្លៃដើម"),Map.entry("effectivePrice","តម្លៃបច្ចុប្បន្ន"),Map.entry("currency","រូបិយប័ណ្ណ"),Map.entry("categories","ប្រភេទ"),Map.entry("brands","ម៉ាក"),Map.entry("orders","ការបញ្ជាទិញ"),Map.entry("payments","ការទូទាត់"),Map.entry("returns","ការត្រឡប់ទំនិញ"),Map.entry("notifications","ការជូនដំណឹង"),Map.entry("roles","តួនាទី"),Map.entry("permissions","សិទ្ធិ"));
            if (translations.containsKey(key)) return translations.get(key);
        }
        return key.replaceAll("([a-z])([A-Z])", "$1 $2").replace('_',' ');
    }
    private static void visit(JsonNode node, String prefix, List<String> rows, int depth, boolean khmer) {
        if (node == null || node.isNull() || depth > 7 || rows.size() >= 100) return;
        if (node.isArray()) {
            if (node.isEmpty()) rows.add(prefix + "[]");
            for (var value : node) visit(value, prefix, rows, depth+1, khmer);
        } else if (node.isObject()) {
            var facts = new ArrayList<String>();
            node.fields().forEachRemaining(e -> {
                if (FIELDS.contains(e.getKey()) && e.getValue().isValueNode() && !e.getValue().isNull()) facts.add(label(e.getKey(),khmer)+": "+("verified".equals(e.getKey()) && e.getValue().isBoolean() ? (e.getValue().asBoolean() ? (khmer ? "បានផ្ទៀងផ្ទាត់" : "verified") : (khmer ? "មិនទាន់ផ្ទៀងផ្ទាត់" : "not verified")) : e.getValue().asText()));
            });
            if (!facts.isEmpty()) rows.add(prefix + String.join("; ",facts));
            node.fields().forEachRemaining(e -> {
                if (Set.of("items","content","data","skus","variants","attributes","categories","subcategories","brands","orders","payments","returns","notifications","roles","permissions","orderItems","refunds").contains(e.getKey()) && e.getValue().isContainerNode()) {
                    if (e.getValue().isArray() && !e.getValue().isEmpty() && e.getValue().get(0).isValueNode()) rows.add(prefix+label(e.getKey(),khmer)+": "+e.getValue());
                    else visit(e.getValue(),prefix+label(e.getKey(),khmer)+": ",rows,depth+1,khmer);
                }
            });
        }
    }
}
