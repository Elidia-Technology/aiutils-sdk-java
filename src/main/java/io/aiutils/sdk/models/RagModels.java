package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class RagModels {

    /** A developer's RAG collection (POST /v1/rag/collections, GET /v1/rag/collections). */
    public static class RagCollection {
        public String id;
        public String name;
        public String kind;
        public String description;
        public Integer dimension;
        @SerializedName("embedding_model")
        public String embeddingModel;
        @SerializedName("document_count")
        public Integer documentCount;
        @SerializedName("chunk_count")
        public Integer chunkCount;
        @SerializedName("created_at")
        public String createdAt;
    }

    public static class RagCollectionList {
        public List<RagCollection> collections;
        public int total;
    }

    /** An ingested document (GET /v1/rag/documents). */
    public static class RagDocument {
        public String id;
        public String title;
        public String collection;
        @SerializedName("source_type")
        public String sourceType;
        @SerializedName("source_ref")
        public String sourceRef;
        @SerializedName("chunk_count")
        public Integer chunkCount;
        @SerializedName("created_at")
        public String createdAt;
    }

    public static class RagDocumentList {
        public List<RagDocument> documents;
        public int total;
    }

    /** The result of POST /v1/rag/ingest. */
    public static class RagIngestResult {
        @SerializedName("document_id")
        public String documentId;
        public String collection;
        public Integer chunks;
        /** True when identical content was already present and nothing was re-embedded. */
        public Boolean skipped;
        public String reason;
    }

    /** One matching chunk from POST /v1/rag/search. */
    public static class RagHit {
        public String id;
        public String content;
        /** Blends semantic and keyword relevance. */
        public Double score;
        @SerializedName("semantic_score")
        public Double semanticScore;
        @SerializedName("keyword_score")
        public Double keywordScore;
        /** Present only when rerank=true was requested. */
        @SerializedName("rerank_score")
        public Double rerankScore;
        public String collection;
        public String title;
        @SerializedName("source_ref")
        public String sourceRef;
        @SerializedName("chunk_index")
        public Integer chunkIndex;
        @SerializedName("document_id")
        public String documentId;
    }

    public static class RagSearchResponse {
        public List<RagHit> results;
        public int count;
        public String query;
    }
}
