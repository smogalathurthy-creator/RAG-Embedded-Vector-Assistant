package com.portfolio.rag.model;

/** Category of a billable / observable AI call. */
public enum UsageEventType {
    CHAT_COMPLETION,
    QUERY_REWRITE,
    EMBEDDING,
    EVALUATION_JUDGE
}
