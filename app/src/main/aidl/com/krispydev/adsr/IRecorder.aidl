package com.krispydev.adsr;

interface IRecorder {
    void destroy() = 16777114;
    void start(int width, int height, int bitRate, int limitSeconds) = 1;
    void stop() = 2;
    long startedAt() = 3;
    String lastError() = 4;
}
