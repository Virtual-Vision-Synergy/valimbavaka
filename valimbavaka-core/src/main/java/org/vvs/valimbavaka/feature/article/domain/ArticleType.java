package org.vvs.valimbavaka.feature.article.domain;

/** Nature of an article: raw material (MP), semi-finished (SF) or finished product. */
public enum ArticleType {
    RAW_MATERIAL("Matière première"),
    SEMI_FINISHED("Semi-fini"),
    FINISHED("Produit fini");

    private final String label;

    ArticleType(String label) {
        this.label = label;
    }

    /** French label printed on the documents. */
    public String label() {
        return label;
    }
}
