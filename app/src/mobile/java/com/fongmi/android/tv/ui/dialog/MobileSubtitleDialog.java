package com.fongmi.android.tv.ui.dialog;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.databinding.DialogPlaybackAccessBinding;
import com.fongmi.android.tv.player.PlayerManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MobileSubtitleDialog extends MobileSheetDialog {
    private DialogPlaybackAccessBinding binding;
    private PlayerManager player;
    private final ActivityResultLauncher<Intent> importer = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (isAdded() && ready() && TrackDialog.applySubtitleFile(result, player)) dismiss();
            });
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            render();
            handler.postDelayed(this, 500);
        }
    };

    public static void show(FragmentActivity activity) {
        var manager = activity.getSupportFragmentManager();
        if (!manager.isStateSaved() && manager.findFragmentByTag("mobile-subtitles") == null)
            new MobileSubtitleDialog().show(manager, "mobile-subtitles");
    }

    @Override protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return binding = DialogPlaybackAccessBinding.inflate(inflater, container, false);
    }

    private boolean ready() {
        if (requireActivity() instanceof ControlDialog.Host host) player = host.playbackPlayer();
        return player != null && !player.isReleased();
    }

    @Override protected void initEvent() {
        binding.close.setOnClickListener(v -> dismiss());
        binding.subtitleImport.setOnClickListener(v -> {
            if (ready()) TrackDialog.chooseSubtitleFile(importer, player);
        });
        binding.subtitleChoose.setOnClickListener(v -> {
            if (!ready()) return;
            TrackDialog.create().player(player).type(C.TRACK_TYPE_TEXT).show(requireActivity());
            dismiss();
        });
        if (requireActivity() instanceof ControlDialog.Host host) {
            MobileSubtitleStyle.bind(binding, host.playbackBinding().player.getSubtitleView(), () -> {
                if (ready()) player.setSubtitleStyle();
            });
        }
        binding.subtitleEarlier.setOnClickListener(v -> adjustOffset(-500));
        binding.subtitleLater.setOnClickListener(v -> adjustOffset(500));
        binding.subtitleReset.setOnClickListener(v -> adjustOffset(0));
    }

    private void adjustOffset(long step) {
        if (!ready()) return;
        long offset = step == 0 ? 0 : Math.max(-600000, Math.min(600000, player.getTextOffsetMs() + step));
        player.setTextOffsetMs(offset);
        render();
    }

    private void render() {
        if (binding == null || !isAdded() || !ready()) return;
        int count = 0;
        List<String> selected = new ArrayList<>();
        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != C.TRACK_TYPE_TEXT) continue;
            count += group.length;
            for (int i = 0; i < group.length; i++) {
                if (group.isTrackSelected(i)) selected.add(MobileSubtitleStyle.trackName(group.getTrackFormat(i), i + 1));
            }
        }
        MediaItem item = player.getCurrentMediaItem();
        int external = item == null || item.localConfiguration == null ? 0 : item.localConfiguration.subtitleConfigurations.size();
        String status = "当前播放器未检测到字幕轨。可导入本地字幕文件，也可以尝试其他播放内核。";
        if (count > 0) {
            String current = selected.isEmpty() ? "字幕已关闭" : "当前选中 " + String.join("、", selected);
            status = "检测到 " + count + " 条字幕轨" + (external > 0 ? "，含外挂字幕" : "") + "\n" + current;
        }
        binding.subtitleStatus.setText(status);
        binding.subtitleChoose.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        boolean canOffset = player.getPlayer().isCommandAvailable(Player.COMMAND_SET_TEXT_OFFSET);
        int visibility = count > 0 && canOffset ? View.VISIBLE : View.GONE;
        binding.subtitleEarlier.setVisibility(visibility);
        binding.subtitleLater.setVisibility(visibility);
        binding.subtitleReset.setVisibility(visibility);
        binding.subtitleOffset.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        binding.subtitleOffset.setText(canOffset ? String.format(Locale.ROOT, "字幕同步 %+.1f 秒", player.getTextOffsetMs() / 1000f)
                : "当前内核不支持字幕同步调整");
    }

    @Override public void onStart() {
        super.onStart();
        handler.post(refresh);
    }

    @Override public void onStop() {
        handler.removeCallbacks(refresh);
        super.onStop();
    }

    @Override public void onDestroyView() {
        handler.removeCallbacks(refresh);
        binding = null;
        player = null;
        super.onDestroyView();
    }
}
