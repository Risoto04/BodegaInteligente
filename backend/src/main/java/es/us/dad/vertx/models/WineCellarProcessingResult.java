package es.us.dad.vertx.models;

public class WineCellarProcessingResult {
    private String homeId;
    private String sensorId;
    private boolean gradientCalculated;
    private boolean shouldCool;
    private boolean stateChanged;
    private double gradient;
    private double maxGradient;
    private double recoveryGradient;
    private boolean previousCoolerState;

    public WineCellarProcessingResult() {
    }

    public WineCellarProcessingResult(String homeId, String sensorId, boolean gradientCalculated, boolean shouldCool,
                                      boolean stateChanged, double gradient, double maxGradient) {
        this(homeId, sensorId, gradientCalculated, shouldCool, stateChanged, gradient, maxGradient, 0.0, false);
    }

    public WineCellarProcessingResult(String homeId, String sensorId, boolean gradientCalculated, boolean shouldCool,
                                      boolean stateChanged, double gradient, double maxGradient,
                                      double recoveryGradient, boolean previousCoolerState) {
        this.homeId = homeId;
        this.sensorId = sensorId;
        this.gradientCalculated = gradientCalculated;
        this.shouldCool = shouldCool;
        this.stateChanged = stateChanged;
        this.gradient = gradient;
        this.maxGradient = maxGradient;
        this.recoveryGradient = recoveryGradient;
        this.previousCoolerState = previousCoolerState;
    }

    public String getHomeId() {
        return homeId;
    }

    public void setHomeId(String homeId) {
        this.homeId = homeId;
    }

    public String getSensorId() {
        return sensorId;
    }

    public void setSensorId(String sensorId) {
        this.sensorId = sensorId;
    }

    public boolean isGradientCalculated() {
        return gradientCalculated;
    }

    public void setGradientCalculated(boolean gradientCalculated) {
        this.gradientCalculated = gradientCalculated;
    }

    public boolean isShouldCool() {
        return shouldCool;
    }

    public void setShouldCool(boolean shouldCool) {
        this.shouldCool = shouldCool;
    }

    public boolean isStateChanged() {
        return stateChanged;
    }

    public void setStateChanged(boolean stateChanged) {
        this.stateChanged = stateChanged;
    }

    public double getGradient() {
        return gradient;
    }

    public void setGradient(double gradient) {
        this.gradient = gradient;
    }

    public double getMaxGradient() {
        return maxGradient;
    }

    public void setMaxGradient(double maxGradient) {
        this.maxGradient = maxGradient;
    }

    public double getRecoveryGradient() {
        return recoveryGradient;
    }

    public void setRecoveryGradient(double recoveryGradient) {
        this.recoveryGradient = recoveryGradient;
    }

    public boolean isPreviousCoolerState() {
        return previousCoolerState;
    }

    public void setPreviousCoolerState(boolean previousCoolerState) {
        this.previousCoolerState = previousCoolerState;
    }
}
