package launcher;

/** Update activity independent of CLI wording and Swing components. */
record UpdateProgress(Stage stage, String version, long received, long total) {
    enum Stage { CHECKING, DOWNLOADING, VERIFYING, INSTALLING }

    static UpdateProgress activity(Stage stage, String version) {
        return new UpdateProgress(stage, version, 0, 0);
    }

    int percent() {
        if (total <= 0) return -1;
        return (int) (Math.max(0, Math.min(received, total)) * 100 / total);
    }
}
