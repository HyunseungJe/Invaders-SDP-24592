package launcher;

/** Serializes window actions on the event dispatch thread. */
final class LauncherState {
    private enum Activity { IDLE, UPDATING, RUNNING, CLOSED }
    private Activity activity = Activity.IDLE;
    private Installation.Installed game;

    Installation.Installed game() { return game; }
    boolean closed() { return activity == Activity.CLOSED; }
    boolean running() { return activity == Activity.RUNNING; }
    boolean canCheck() { return activity == Activity.IDLE; }
    boolean canPlay() { return canCheck() && game != null; }

    boolean beginCheck() {
        if (!canCheck()) return false;
        activity = Activity.UPDATING;
        return true;
    }

    void checked(Installation.Installed verified) {
        if (activity != Activity.UPDATING) return;
        game = verified;
        activity = Activity.IDLE;
    }

    void checkFailed() {
        // An exception means the updater could not return a verified fallback.
        checked(null);
    }

    boolean beginPlay() {
        if (!canPlay()) return false;
        activity = Activity.RUNNING;
        return true;
    }

    void gameClosed() {
        if (activity == Activity.RUNNING) activity = Activity.IDLE;
    }

    boolean close() {
        if (running() || closed()) return false;
        activity = Activity.CLOSED;
        return true;
    }
}
