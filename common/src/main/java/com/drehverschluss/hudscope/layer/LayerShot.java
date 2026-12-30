package com.drehverschluss.hudscope.layer;

/** What one look saw at one place of a layer, enough to make a {@link LayerPicture} of it. */
public final class LayerShot {
    final LayerRecording recording;
    /** In the recording. */
    final LayerBox recorded;
    /** Where its mod draws it. */
    final LayerBox box;
    final double alpha;

    LayerShot(LayerRecording recording, LayerBox recorded, LayerBox box, double alpha) {
        this.recording = recording;
        this.recorded = recorded;
        this.box = box;
        this.alpha = alpha;
    }
}
