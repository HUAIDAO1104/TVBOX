package com.fongmi.android.tv.ui.dialog;

import androidx.media3.ui.SubtitleView;
import com.fongmi.android.tv.databinding.DialogPlaybackAccessBinding;
import com.fongmi.android.tv.setting.PlayerSetting;

final class MobileSubtitleStyle {
    private MobileSubtitleStyle() {}

    static String trackName(androidx.media3.common.Format format, int index) {
        if (format.label != null) return format.label;
        if (format.language != null) return format.language;
        return "字幕 " + index;
    }

    static void bind(DialogPlaybackAccessBinding binding, SubtitleView view, Runnable apply) {
        binding.smaller.setOnClickListener(v -> {
            view.subTextSize(0.002f);
            PlayerSetting.putSubtitleTextSize(view.getTextSize());
            apply.run();
        });
        binding.larger.setOnClickListener(v -> {
            view.addTextSize(0.002f);
            PlayerSetting.putSubtitleTextSize(view.getTextSize());
            apply.run();
        });
        binding.moveUp.setOnClickListener(v -> {
            view.addPosition(0.005f);
            PlayerSetting.putSubtitlePosition(view.getPosition());
            apply.run();
        });
        binding.moveDown.setOnClickListener(v -> {
            view.subPosition(0.005f);
            PlayerSetting.putSubtitlePosition(view.getPosition());
            apply.run();
        });
        binding.styleReset.setOnClickListener(v -> {
            view.reset();
            PlayerSetting.putSubtitleTextSize(0f);
            PlayerSetting.putSubtitlePosition(0f);
            apply.run();
        });
    }
}
