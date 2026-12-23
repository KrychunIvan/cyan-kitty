package ua.wildwinner.cyankitty.theme;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A number with its unit; no unit is an empty string. */
final class Quantity implements Comparable<Quantity> {

    private static final int PRECISION = 4;

    final double value;
    final String unit;

    Quantity(double value, String unit) {
        this.value = value;
        this.unit = unit;
    }

    Quantity plus(Quantity other) {
        requireSameUnit(other);

        return new Quantity(value + other.value, unit);
    }

    Quantity times(Quantity other) {
        if (!unit.isEmpty() && !other.unit.isEmpty()) {
            throw new IllegalArgumentException(this + " can't be multiplied by " + other);
        }

        return new Quantity(value * other.value, unit + other.unit);
    }

    Quantity divide(Quantity other) {
        if (other.value == 0) {
            throw new IllegalArgumentException(this + " is divided by zero");
        }
        if (other.unit.isEmpty()) {
            return new Quantity(value / other.value, unit);
        }
        requireSameUnit(other);

        return new Quantity(value / other.value, "");
    }

    Quantity round(Quantity step) {
        return new Quantity(Math.round(divide(step).value) * step.value, unit);
    }

    @Override
    public int compareTo(Quantity other) {
        requireSameUnit(other);

        return Double.compare(value, other.value);
    }

    private void requireSameUnit(Quantity other) {
        if (!unit.equals(other.unit)) {
            throw new IllegalArgumentException(this + " and " + other + " have different units");
        }
    }

    @Override
    public String toString() {
        return BigDecimal.valueOf(value)
                .setScale(PRECISION, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString() + unit;
    }
}
