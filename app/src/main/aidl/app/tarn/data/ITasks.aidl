package app.tarn.data;

/** What Tarn asks of its helper, which Shizuku runs with the rights of Android's shell. */
interface ITasks {
    String list() = 1;
    void remove(int taskId) = 2;
    void allowPhoneGrey() = 3;
    void turnScreenOff() = 4;
    /** Shizuku calls this to end the helper. */
    void destroy() = 16777114;
}
