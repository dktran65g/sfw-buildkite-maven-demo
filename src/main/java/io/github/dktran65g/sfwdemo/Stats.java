package io.github.dktran65g.sfwdemo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Count, sum, mean and sorted values for a comma-separated list of numbers. */
public record Stats(int count, double sum, double mean, List<Double> sorted) {

    /** Parses "3,1,2". Empty parts are skipped; any other non-number throws IllegalArgumentException. */
    public static Stats of(String raw) {
        List<Double> values = new ArrayList<>();
        if (raw != null) {
            for (String part : raw.split(",")) {
                String p = part.strip();
                if (p.isEmpty()) {
                    continue;
                }
                try {
                    values.add(Double.parseDouble(p));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("not a number: " + p, e);
                }
            }
        }
        if (values.isEmpty()) {
            throw new IllegalArgumentException("n is required, e.g. /stats?n=3,1,2");
        }
        Collections.sort(values);
        double sum = values.stream().mapToDouble(Double::doubleValue).sum();
        return new Stats(values.size(), sum, sum / values.size(), List.copyOf(values));
    }
}
