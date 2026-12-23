package ua.wildwinner.cyankitty.support;

import org.eclipse.swt.graphics.Point;
import org.junit.jupiter.api.Test;

import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class ModelComparatorTest {

    @Test
    void sortsByTheElementsAndNotByTheirLabels() {
        Point[] points = {new Point(10, 1), new Point(9, 2), new Point(9, 1)};
        new ModelComparator<Point>(Comparator.<Point>comparingInt(p -> p.x).thenComparingInt(p -> p.y)).sort(null, points);
        assertArrayEquals(new Point[]{new Point(9, 1), new Point(9, 2), new Point(10, 1)}, points);
    }
}
