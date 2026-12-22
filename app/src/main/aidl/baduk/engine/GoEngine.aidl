package baduk.engine;

/**
 * What an engine app offers to Baduk. Both apps have a copy of this file, which must stay the same.
 *
 * The service answers the action "baduk.engine.GoEngine" and is protected by the signature
 * permission "io.github.enricodelazzari.baduk.permission.ENGINE".
 */
interface GoEngine {
    /** The names of the levels, the weakest first. */
    String[] levels();

    /** False while something is missing, such as a download: the app of the engine deals with it. */
    boolean isReady();

    /**
     * Sends GTP commands, one per line, and returns the answer to the last one. Nothing is
     * remembered between calls, so the commands must include the whole position. Throws
     * IllegalStateException if the engine fails; the next call starts it again.
     */
    String run(String level, String commands);

    /**
     * Like run, but at full strength, to review a game. The last command is kata-search_analyze,
     * a KataGo extension whose answer gives the values for Black. Added later: older engines do
     * not have it, so it must stay after the other methods.
     */
    String analyze(String commands);

    /** Whether analyzeDeeply can be used: its network is an optional download. */
    boolean canAnalyzeDeeply();

    /** Like analyze, but with a stronger and much slower network. */
    String analyzeDeeply(String commands);
}
