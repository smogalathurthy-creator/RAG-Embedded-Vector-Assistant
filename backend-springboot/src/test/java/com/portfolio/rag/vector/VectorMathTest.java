package com.portfolio.rag.vector;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class VectorMathTest {

    @Test
    void cosineOfIdenticalVectorsIsOne() {
        assertThat(VectorMath.cosine(List.of(1d, 2d, 3d), List.of(1d, 2d, 3d))).isCloseTo(1d, within(1e-9));
    }

    @Test
    void cosineOfOrthogonalVectorsIsZero() {
        assertThat(VectorMath.cosine(List.of(1d, 0d), List.of(0d, 1d))).isCloseTo(0d, within(1e-9));
    }

    @Test
    void invalidInputsReturnZero() {
        assertThat(VectorMath.cosine(List.of(1d), List.of(1d, 2d))).isZero();
        assertThat(VectorMath.cosine(null, List.of(1d))).isZero();
        assertThat(VectorMath.cosine(List.of(0d, 0d), List.of(1d, 1d))).isZero();
    }

    @Test
    void atlasScoreMapsCosineToUnitInterval() {
        assertThat(VectorMath.atlasCosineScore(1d)).isEqualTo(1d);
        assertThat(VectorMath.atlasCosineScore(-1d)).isEqualTo(0d);
        assertThat(VectorMath.atlasCosineScore(0d)).isEqualTo(0.5d);
    }
}
