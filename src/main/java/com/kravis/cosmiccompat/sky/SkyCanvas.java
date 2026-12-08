package com.kravis.cosmiccompat.sky;

import com.mojang.blaze3d.pipeline.TextureTarget;
import net.soul.shade.api.registry.attachment.AttachmentRegistration;
import net.soul.shade.impl.client.extension.maintarget.MainTargetExtension;

/**
 * Off-screen copy of the screen that Cosmic's sky is drawn into while a shader pack runs.
 * While it stands in as Minecraft's main target, Soul Shade casts the main target to MainTargetExtension,
 * so it answers those calls. Cosmic 0.1.0.3 registers no extra main-target outputs, so there are none here.
 */
final class SkyCanvas extends TextureTarget implements MainTargetExtension {

    SkyCanvas(int width, int height) {
        super(width, height, true, net.minecraft.client.Minecraft.ON_OSX);
    }

    @Override
    public int getAttachmentTextureId(String modId, String name) {
        return -1;
    }

    @Override
    public AttachmentRegistration getAttachmentRegistration(String modId, String name) {
        return null;
    }

    @Override
    public void shade$setAttachmentEnabled(String fullId, boolean enabled) {
    }

    @Override
    public void shade$bindWriteWithMRT(boolean setViewport) {
        bindWrite(setViewport);
    }
}
