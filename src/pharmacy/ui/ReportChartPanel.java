package pharmacy.ui;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

// Pure Java2D chart component (no external libraries) for vertical or horizontal bar charts.
public class ReportChartPanel extends JPanel {

    public enum Orientation {
        VERTICAL,
        HORIZONTAL
    }

    private final String chartTitle;
    private final Orientation orientation;
    private final Color barColor;
    private LinkedHashMap<String, Double> data = new LinkedHashMap<>();

    public ReportChartPanel(String chartTitle, Orientation orientation, Color barColor) {
        this.chartTitle = chartTitle;
        this.orientation = orientation;
        this.barColor = barColor;
        setBackground(Color.WHITE);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(215, 222, 230)),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));
        setPreferredSize(new Dimension(420, 210));
    }

    public void setData(LinkedHashMap<String, Double> data) {
        this.data = data != null ? data : new LinkedHashMap<>();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();

            // Chart title
            g2.setFont(new Font("SansSerif", Font.BOLD, 13));
            g2.setColor(new Color(28, 52, 77));
            g2.drawString(chartTitle, 14, 22);

            if (data.isEmpty()) {
                g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
                g2.setColor(Color.GRAY);
                String msg = "No chart data available for this selection.";
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(msg, (width - fm.stringWidth(msg)) / 2, height / 2);
                return;
            }

            if (orientation == Orientation.VERTICAL) {
                drawVerticalBars(g2, width, height);
            } else {
                drawHorizontalBars(g2, width, height);
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawVerticalBars(Graphics2D g2, int width, int height) {
        int left = 42;
        int right = width - 16;
        int top = 38;
        int bottom = height - 30;
        int chartW = Math.max(40, right - left);
        int chartH = Math.max(40, bottom - top);

        double maxVal = findMaxValue();
        if (maxVal <= 0) {
            maxVal = 1.0;
        }

        // Baseline and light grid
        g2.setColor(new Color(235, 240, 245));
        for (int i = 1; i <= 3; i++) {
            int y = bottom - (chartH * i / 3);
            g2.drawLine(left, y, right, y);
        }
        g2.setColor(new Color(180, 190, 200));
        g2.drawLine(left, top, left, bottom);
        g2.drawLine(left, bottom, right, bottom);

        ArrayList<Map.Entry<String, Double>> entries = new ArrayList<>(data.entrySet());
        int count = Math.min(entries.size(), 10);
        int startIndex = Math.max(0, entries.size() - count);

        int slotW = chartW / count;
        int barW = Math.max(14, Math.min(46, slotW - 14));

        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        FontMetrics fm = g2.getFontMetrics();

        for (int i = 0; i < count; i++) {
            Map.Entry<String, Double> entry = entries.get(startIndex + i);
            double val = Math.max(0.0, entry.getValue());
            int barH = (int) Math.round((val / maxVal) * (chartH - 12));
            int x = left + i * slotW + (slotW - barW) / 2;
            int y = bottom - barH;

            g2.setColor(barColor);
            g2.fillRoundRect(x, y, barW, barH, 6, 6);

            // Value above bar
            g2.setColor(new Color(45, 55, 65));
            String valText = formatCompactMoney(val);
            int valX = x + (barW - fm.stringWidth(valText)) / 2;
            g2.drawString(valText, Math.max(left + 2, valX), Math.max(top + 10, y - 4));

            // X label
            String label = truncate(entry.getKey(), 9);
            int lblX = x + (barW - fm.stringWidth(label)) / 2;
            g2.drawString(label, Math.max(left, lblX), bottom + 15);
        }
    }

    private void drawHorizontalBars(Graphics2D g2, int width, int height) {
        int left = 110;
        int right = width - 78;
        int top = 36;
        int bottom = height - 14;
        int chartW = Math.max(60, right - left);
        int chartH = Math.max(40, bottom - top);

        double maxVal = findMaxValue();
        if (maxVal <= 0) {
            maxVal = 1.0;
        }

        ArrayList<Map.Entry<String, Double>> entries = new ArrayList<>(data.entrySet());
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        int count = Math.min(entries.size(), 6);

        int rowH = chartH / count;
        int barH = Math.max(12, Math.min(24, rowH - 8));

        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        FontMetrics fm = g2.getFontMetrics();

        for (int i = 0; i < count; i++) {
            Map.Entry<String, Double> entry = entries.get(i);
            double val = Math.max(0.0, entry.getValue());
            int barW = (int) Math.round((val / maxVal) * chartW);
            int y = top + i * rowH + (rowH - barH) / 2;

            // Category label on left
            g2.setColor(new Color(45, 55, 65));
            String label = truncate(entry.getKey(), 13);
            g2.drawString(label, 14, y + barH / 2 + 4);

            // Track background
            g2.setColor(new Color(240, 244, 248));
            g2.fillRoundRect(left, y, chartW, barH, 6, 6);

            // Bar
            g2.setColor(barColor);
            g2.fillRoundRect(left, y, Math.max(3, barW), barH, 6, 6);

            // Value label on right
            g2.setColor(new Color(40, 50, 60));
            String valText = formatCompactMoney(val);
            g2.drawString(valText, left + chartW + 8, y + barH / 2 + 4);
        }
    }

    private double findMaxValue() {
        double max = 0.0;
        for (Double val : data.values()) {
            if (val != null && val > max) {
                max = val;
            }
        }
        return max;
    }

    private String formatCompactMoney(double value) {
        if (value >= 1000000) {
            return String.format("%.1fM", value / 1000000.0);
        }
        if (value >= 1000) {
            return String.format("%.1fk", value / 1000.0);
        }
        return String.format("%.0f", value);
    }

    private String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 1) + ".";
    }
}
