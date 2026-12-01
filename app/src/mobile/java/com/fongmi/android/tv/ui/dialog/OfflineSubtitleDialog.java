package com.fongmi.android.tv.ui.dialog;

import android.view.View;
import androidx.fragment.app.FragmentActivity;
import androidx.media3.common.*;
import androidx.media3.ui.PlayerView;
import com.fongmi.android.tv.databinding.DialogPlaybackAccessBinding;
import com.google.android.material.bottomsheet.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.*;

/** Subtitle controls for the downloaded media and its saved tracks. */
public final class OfflineSubtitleDialog {
    public static BottomSheetDialog show(FragmentActivity activity, Player player, PlayerView view) {
        var binding = DialogPlaybackAccessBinding.inflate(activity.getLayoutInflater());
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        dialog.setContentView(binding.getRoot());
        binding.subtitleImport.setVisibility(View.GONE);
        binding.close.setOnClickListener(v -> dialog.dismiss());
        MobileSubtitleStyle.bind(binding, view.getSubtitleView(), () -> {});
        List<TrackSelectionOverride> overrides = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        labels.add("关闭字幕");
        int[] selected = {0};
        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != C.TRACK_TYPE_TEXT) continue;
            for (int i = 0; i < group.length; i++) {
                labels.add(MobileSubtitleStyle.trackName(group.getTrackFormat(i), labels.size()));
                overrides.add(new TrackSelectionOverride(group.getMediaTrackGroup(), i));
                if (group.isTrackSelected(i)) selected[0] = labels.size() - 1;
            }
        }
        Runnable updateTrack = () -> binding.subtitleStatus.setText(overrides.isEmpty()
                ? "本地视频未检测到字幕轨。可到下载管理补存此片源提供的外挂字幕。"
                : "本地字幕 " + overrides.size() + " 条 · " + labels.get(selected[0]));
        updateTrack.run();
        binding.subtitleChoose.setText("选择本地字幕轨");
        binding.subtitleChoose.setVisibility(overrides.isEmpty() ? View.GONE : View.VISIBLE);
        binding.subtitleChoose.setOnClickListener(v -> new MaterialAlertDialogBuilder(activity)
                .setTitle("本地字幕").setSingleChoiceItems(labels.toArray(new String[0]), selected[0], (picker, which) -> {
                    var parameters = player.getTrackSelectionParameters().buildUpon()
                            .clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, which == 0);
                    if (which > 0) parameters.setOverrideForType(overrides.get(which - 1));
                    player.setTrackSelectionParameters(parameters.build());
                    selected[0] = which;
                    updateTrack.run();
                    picker.dismiss();
                }).setNegativeButton("关闭", null).show());
        boolean canOffset = !overrides.isEmpty() && player.isCommandAvailable(Player.COMMAND_SET_TEXT_OFFSET);
        for (View control : List.of(binding.subtitleEarlier, binding.subtitleLater, binding.subtitleReset, binding.subtitleOffset))
            control.setVisibility(canOffset ? View.VISIBLE : View.GONE);
        Runnable refresh = () -> binding.subtitleOffset.setText(
                String.format(Locale.ROOT, "字幕同步 %+.1f 秒", player.getTextOffsetMs() / 1000f));
        binding.subtitleEarlier.setOnClickListener(v -> {
            player.setTextOffsetMs(Math.max(-600000, player.getTextOffsetMs() - 500));
            refresh.run();
        });
        binding.subtitleLater.setOnClickListener(v -> {
            player.setTextOffsetMs(Math.min(600000, player.getTextOffsetMs() + 500));
            refresh.run();
        });
        binding.subtitleReset.setOnClickListener(v -> {
            player.setTextOffsetMs(0);
            refresh.run();
        });
        if (canOffset) refresh.run();
        dialog.setOnShowListener(d -> {
            android.widget.FrameLayout sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet == null) return;
            sheet.getLayoutParams().height = Math.round(activity.getResources().getDisplayMetrics().heightPixels * 0.82f);
            sheet.requestLayout();
            BottomSheetBehavior.from(sheet).setState(BottomSheetBehavior.STATE_EXPANDED);
        });
        dialog.show();
        return dialog;
    }
}
