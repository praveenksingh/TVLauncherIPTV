package com.gathin.tvhome;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

/**
 * A picture of a fixed size on a page (a poster, a still, a face). An ImageView asks for a layout of the whole
 * screen each time it is given a picture of a different size; these never change size, so that request is
 * dropped. `shown` runs once a picture has been set, to fade it in. Shared by the home screen and IPTV.
 */
final class Art extends ImageView {
    private boolean changing;
    /** Run once a picture has been set (to fade it in). */
    Runnable shown;

    Art(Context c) {
        super(c);
    }

    @Override
    public void setImageDrawable(Drawable d) {
        changing = true;
        super.setImageDrawable(d);
        changing = false;
        if (d != null && shown != null) shown.run();
    }

    @Override
    public void requestLayout() {
        if (!changing) super.requestLayout();
    }
}
