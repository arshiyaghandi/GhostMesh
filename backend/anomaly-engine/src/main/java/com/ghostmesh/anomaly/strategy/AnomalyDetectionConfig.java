package com.ghostmesh.anomaly.strategy;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "ghostmesh.anomaly")
public class AnomalyDetectionConfig {

    private int minSamples = 5;
    private double zScoreThreshold = 2.5;
    private double movingAvgDeviationRatio = 0.35;
    private double ewmaDeviationRatio = 0.30;
    private double trendSlopeThreshold = 15.0;
    private double stdDevCvThreshold = 0.40;

    public int getMinSamples() { return minSamples; }
    public void setMinSamples(int minSamples) { this.minSamples = minSamples; }

    public double getZScoreThreshold() { return zScoreThreshold; }
    public void setZScoreThreshold(double zScoreThreshold) { this.zScoreThreshold = zScoreThreshold; }

    public double getMovingAvgDeviationRatio() { return movingAvgDeviationRatio; }
    public void setMovingAvgDeviationRatio(double movingAvgDeviationRatio) { this.movingAvgDeviationRatio = movingAvgDeviationRatio; }

    public double getEwmaDeviationRatio() { return ewmaDeviationRatio; }
    public void setEwmaDeviationRatio(double ewmaDeviationRatio) { this.ewmaDeviationRatio = ewmaDeviationRatio; }

    public double getTrendSlopeThreshold() { return trendSlopeThreshold; }
    public void setTrendSlopeThreshold(double trendSlopeThreshold) { this.trendSlopeThreshold = trendSlopeThreshold; }

    public double getStdDevCvThreshold() { return stdDevCvThreshold; }
    public void setStdDevCvThreshold(double stdDevCvThreshold) { this.stdDevCvThreshold = stdDevCvThreshold; }
}
