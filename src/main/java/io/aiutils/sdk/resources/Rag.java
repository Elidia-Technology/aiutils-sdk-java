package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.RagModels.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Rag {
    private final HttpTransport transport;

    public Rag(HttpTransport transport) {
        this.transport = transport;
    }

    /** Create a collection, or return the existing one with that name. */
    public RagCollection createCollection(String name, String kind, String description) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("kind", kind != null ? kind : "user");
        body.put("description", description);
        return transport.request("POST", "/v1/rag/collections", body, RagCollection.class);
    }

    /** List your collections with document and chunk counts. */
    public List<RagCollection> listCollections() {
        RagCollectionList resp = transport.request("GET", "/v1/rag/collections", null,
                RagCollectionList.class);
        return resp != null && resp.collections != null ? resp.collections : List.of();
    }

    /** Delete a collection and everything in it. Not reversible. */
    public void deleteCollection(String name) {
        transport.request("DELETE", "/v1/rag/collections/" + name, null, Void.class);
    }

    /**
     * Chunk, embed and store {@code content} in {@code collection}.
     * Re-ingesting identical content is a no-op and returns {@code skipped=true}.
     */
    public RagIngestResult ingest(String collection, String content, String title,
                                  String sourceType, String sourceRef, String kind,
                                  Map<String, Object> meta) {
        Map<String, Object> body = new HashMap<>();
        body.put("collection", collection);
        body.put("content", content);
        body.put("title", title);
        body.put("source_type", sourceType != null ? sourceType : "text");
        body.put("source_ref", sourceRef);
        body.put("kind", kind != null ? kind : "user");
        body.put("meta", meta);
        return transport.request("POST", "/v1/rag/ingest", body, RagIngestResult.class);
    }

    /**
     * Hybrid search — semantic similarity blended with keyword matching.
     * Returns chunks, never a written answer.
     */
    public List<RagHit> search(String query, String collection, int topK,
                               double semanticWeight, boolean rerank,
                               boolean includeSelfLearning) {
        Map<String, Object> body = new HashMap<>();
        body.put("query", query);
        body.put("collection", collection);
        body.put("top_k", topK);
        body.put("semantic_weight", semanticWeight);
        body.put("rerank", rerank);
        body.put("include_self_learning", includeSelfLearning);
        RagSearchResponse resp = transport.request("POST", "/v1/rag/search", body,
                RagSearchResponse.class);
        return resp != null && resp.results != null ? resp.results : List.of();
    }

    /**
     * The platform's curated corpora (read-only). Each entry carries
     * {@code name}, {@code family} and {@code approx_rows}; {@code samples=true}
     * adds a real excerpt from each.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> corpora(String family, boolean samples) {
        StringBuilder path = new StringBuilder("/v1/rag/corpora?samples=").append(samples);
        if (family != null && !family.isEmpty()) {
            path.append("&family=").append(family);
        }
        Map<String, Object> resp = transport.request("GET", path.toString(), null, Map.class);
        if (resp != null && resp.get("corpora") instanceof List) {
            return (List<Map<String, Object>>) resp.get("corpora");
        }
        return List.of();
    }

    /**
     * Semantic search across the named platform corpora. Returns
     * {@code hits}, {@code searched}, {@code returned_nothing} and {@code failed}.
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> searchCorpora(String query, List<String> corpora,
                                             int topK, double minSimilarity) {
        if (corpora == null || corpora.isEmpty()) {
            throw new IllegalArgumentException(
                    "Name at least one corpus — call corpora() to see what exists.");
        }
        Map<String, Object> body = new HashMap<>();
        body.put("query", query);
        body.put("corpora", corpora);
        body.put("top_k", topK);
        body.put("min_similarity", minSimilarity);
        return transport.request("POST", "/v1/rag/corpora/search", body, Map.class);
    }

    /** List ingested documents, optionally within one collection. */
    public List<RagDocument> listDocuments(String collection) {
        String path = (collection != null && !collection.isEmpty())
                ? "/v1/rag/documents?collection=" + collection
                : "/v1/rag/documents";
        RagDocumentList resp = transport.request("GET", path, null, RagDocumentList.class);
        return resp != null && resp.documents != null ? resp.documents : List.of();
    }

    /** Delete one document and its chunks. */
    public void deleteDocument(String documentId) {
        transport.request("DELETE", "/v1/rag/documents/" + documentId, null, Void.class);
    }
}
