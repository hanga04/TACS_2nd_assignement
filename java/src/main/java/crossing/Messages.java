package crossing;

/**
 * Every message between the components of SPEC.md, section 3.1 (Table 4), and
 * every entry of the event log. Each one prints as the expected logs in
 * scenarios/ write it, such as {@code BarOut(Motor(Lower))}.
 */
public final class Messages {
    private Messages() {}

    public enum Track { A, B }

    /** What a track controller receives, from its two sensors. */
    public enum TrackIn { Approach, Exit }

    /** What a track controller sends to the barrier controller. */
    public enum TrackOut { Request, Release }

    /**
     * What the barrier controller receives: the tracks' requests and releases,
     * the barriers' sensors, and its own timer.
     */
    public enum BarrierIn { Request, Release, Lowered, Raised, Timeout }

    public enum Motion { Lower, Raise }

    public enum LightsMode { Flashing, Off }

    /** What the barrier controller decides to do. */
    public sealed interface BarrierOut {
        record Lights(LightsMode mode) implements BarrierOut { // to the hardware
            @Override public String toString() { return "Lights(" + mode + ")"; }
        }
        record Motor(Motion motion) implements BarrierOut { // to the hardware
            @Override public String toString() { return "Motor(" + motion + ")"; }
        }
        record Alarm() implements BarrierOut { // to the hardware: the siren
            @Override public String toString() { return "Alarm"; }
        }
        record StartTimer(long ms) implements BarrierOut { // replaces any running timer
            @Override public String toString() { return "StartTimer(" + ms + ")"; }
        }
        record StopTimer() implements BarrierOut {
            @Override public String toString() { return "StopTimer"; }
        }
    }

    /** One line of the event log. */
    public sealed interface Entry {
        record In(Track track, TrackIn input) implements Entry { // received by a track controller
            @Override public String toString() { return "In(" + track + ", " + input + ")"; }
        }
        record Out(Track track, TrackOut output) implements Entry { // sent by a track controller
            @Override public String toString() { return "Out(" + track + ", " + output + ")"; }
        }
        record BarIn(BarrierIn input) implements Entry { // received by the barrier controller
            @Override public String toString() { return "BarIn(" + input + ")"; }
        }
        record BarOut(BarrierOut output) implements Entry { // sent or done by the barrier controller
            @Override public String toString() { return "BarOut(" + output + ")"; }
        }
    }
}
