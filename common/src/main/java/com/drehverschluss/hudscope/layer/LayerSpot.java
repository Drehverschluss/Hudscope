package com.drehverschluss.hudscope.layer;

/**
 * Where a mod draws a HUD layer, for every size of the screen: the layer hangs on the point {@code shareX, shareY} of the screen (0 left or
 * top, 0.5 middle, 1 right or bottom, or any share in between), and the box is that many GUI pixels away from it.
 *
 * @param box          the box at a screen of the size 0
 * @param followsBars  the layer moves with the heights the bars of the game report ({@code Gui.leftHeight/rightHeight})
 * @param leftHeight   the heights it was drawn with
 */
public record LayerSpot(double shareX, double shareY, LayerBox box, boolean followsBars, int leftHeight, int rightHeight) {
    /** A layer nobody has seen yet: a box in the middle of the screen. */
    public static final LayerSpot UNSEEN = new LayerSpot(0.5, 0.5, new LayerBox(-50, -12, 50, 12), false, 0, 0);
    /** Shares this close to an edge or the middle are that. */
    private static final double SAME = 0.005;

    /** The box on a screen of this size. */
    public LayerBox on(int width, int height) {
        return box.moved(shareX * width, shareY * height);
    }

    /** From a box seen on a screen of this size. */
    public static LayerSpot of(LayerBox seen, double shareX, double shareY, int width, int height, boolean followsBars, int leftHeight, int rightHeight) {
        return new LayerSpot(shareX, shareY, seen.moved(-shareX * width, -shareY * height), followsBars, leftHeight, rightHeight);
    }

    /**
     * The share of the screen a layer hangs on along one axis: how far its middle moved while the screen grew by {@code grown}.
     */
    public static double share(double start, double end, double startThen, double endThen, double grown) {
        double share = (startThen + endThen - start - end) / 2 / grown;
        for (double plain : new double[] {0, 0.5, 1}) {
            if (Math.abs(share - plain) < SAME) {
                return plain;
            }
        }
        return Math.max(0, Math.min(1, share));
    }

    /** The share if it could not be measured: by the third of the screen the middle of the box is in. */
    public static double guess(double middle, double size) {
        return middle < size / 3 ? 0 : middle < size * 2 / 3 ? 0.5 : 1;
    }
}
