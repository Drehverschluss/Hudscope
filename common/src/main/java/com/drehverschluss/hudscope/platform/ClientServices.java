package com.drehverschluss.hudscope.platform;

import com.drehverschluss.hudscope.platform.services.IHudPlatform;

/**
 * Services that only exist on the client. Kept apart from {@link Services}, so a dedicated server never loads their
 * implementations (they touch client classes such as {@code ShaderInstance}).
 */
public final class ClientServices {
    public static final IHudPlatform HUD = Services.load(IHudPlatform.class);

    private ClientServices() {}
}
