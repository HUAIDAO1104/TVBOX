package com.fongmi.android.tv.ui.dialog;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.DialogDanmakuSettingBinding;
import com.fongmi.android.tv.player.PlayerManager;
import com.fongmi.android.tv.player.danmaku.DanmakuStatus;
import com.fongmi.android.tv.ui.activity.OfflinePlayerActivity;
import com.fongmi.android.tv.setting.DanmakuSetting;
import com.fongmi.android.tv.ui.fragment.SettingDanmakuFragment;

/** Phone display preferences are shared by the streaming player, downloads and app settings. */
public final class MobileDanmakuDialog extends MobileSheetDialog {
    public interface Host extends DanmakuSettingDialog.DisplayHost {
        void applyDanmakuDisplay();
    }

    private DialogDanmakuSettingBinding binding;
    private DanmakuSettingPanel panel;

    private final androidx.activity.result.ActivityResultLauncher<String[]> localXml =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && getActivity() instanceof OfflinePlayerActivity offline)
                    offline.importLocalDanmaku(uri, () -> {
                        if (binding != null) binding.sourceStatus.setText(offline.localDanmakuStatus());
                    });
            });

    public static void show(FragmentActivity activity) {
        var manager = activity.getSupportFragmentManager();
        if (!manager.isStateSaved() && manager.findFragmentByTag("mobile-danmaku") == null)
            new MobileDanmakuDialog().show(manager, "mobile-danmaku");
    }

    @Override protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent) {
        return binding = DialogDanmakuSettingBinding.inflate(inflater, parent, false);
    }

    @Override protected void initView() {
        binding.search.setVisibility(View.GONE);
        binding.ai.setVisibility(View.GONE);
        binding.reset.setText("重置本组");
        binding.tabSource.setVisibility(View.VISIBLE);
        panel = new DanmakuSettingPanel(binding, true, this::bindExtras, this::applyToPlayer);
        panel.bind();
        binding.timing.preciseOffset.setVisibility(View.VISIBLE);
        binding.timing.offsetEarlier.setOnClickListener(v -> setOffset(DanmakuSetting.getTimeOffsetMs() - 500));
        binding.timing.offsetLater.setOnClickListener(v -> setOffset(DanmakuSetting.getTimeOffsetMs() + 500));
        binding.timing.offsetZero.setOnClickListener(v -> setOffset(0));
        binding.tabGroup.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked) return;
            boolean sources = id == R.id.tabSource;
            binding.sourcePanel.setVisibility(sources ? View.VISIBLE : View.GONE);
            binding.reset.setVisibility(sources ? View.INVISIBLE : View.VISIBLE);
            if (sources) {
                binding.appearance.getRoot().setVisibility(View.GONE);
                binding.timing.getRoot().setVisibility(View.GONE);
                binding.density.getRoot().setVisibility(View.GONE);
                binding.display.getRoot().setVisibility(View.GONE);
                showSources();
            }
            binding.settingsScroll.scrollTo(0, 0);
        });
    }

    private void applyToPlayer() {
        if (requireActivity() instanceof Host host) host.applyDanmakuDisplay();
    }

    private void bindExtras(int tab) {
        if (tab == 0) {
            var a = binding.appearance;
            a.mobileExtras.setVisibility(View.VISIBLE);
            panel.setupFloat(a.baseSizeSlider, a.baseSizeValue, DanmakuSetting.getBaseTextSize(), "%.0f sp", DanmakuSetting::putBaseTextSize);
            panel.setupFloat(a.shadowRadiusSlider, a.shadowRadiusValue, DanmakuSetting.getShadowRadius(), "%.2f", DanmakuSetting::putShadowRadius);
            int[] fonts = {R.id.fontDefault, R.id.fontSerif, R.id.fontMono};
            a.fontGroup.setOnCheckedStateChangeListener(null);
            a.fontGroup.check(fonts[DanmakuSetting.getFontFamily()]);
            a.fontGroup.setOnCheckedStateChangeListener((group, ids) -> {
                if (ids.isEmpty()) return;
                int selected = ids.get(0);
                DanmakuSetting.putFontFamily(selected == R.id.fontSerif ? 1 : selected == R.id.fontMono ? 2 : 0);
                applyToPlayer();
            });
        } else if (tab == 1) {
            var timing = binding.timing;
            timing.mobileExtras.setVisibility(View.VISIBLE);
            panel.setupFloat(timing.scrollSpeedSlider, timing.scrollSpeedValue, DanmakuSetting.getScrollSpeed(), "%.2f×", DanmakuSetting::putScrollSpeed);
        } else if (tab == 2) {
            var density = binding.density;
            density.mobileExtras.setVisibility(View.VISIBLE);
            panel.setupSwitch(density.overlapScroll, DanmakuSetting.allowScrollOverlap(), DanmakuSetting::putScrollOverlap);
            panel.setupSwitch(density.overlapTop, DanmakuSetting.allowTopOverlap(), DanmakuSetting::putTopOverlap);
            panel.setupSwitch(density.overlapBottom, DanmakuSetting.allowBottomOverlap(), DanmakuSetting::putBottomOverlap);
            panel.setupSwitch(density.overlapReverse, DanmakuSetting.allowReverseOverlap(), DanmakuSetting::putReverseOverlap);
        }
    }

    private void setOffset(long offset) {
        DanmakuSetting.putTimeOffsetMs(offset);
        long saved = DanmakuSetting.getTimeOffsetMs();
        var slider = binding.timing.timeOffsetSlider;
        slider.setValue(Math.round(saved / 500f) * 500f);
        binding.timing.timeOffsetValue.setText(String.format(java.util.Locale.getDefault(), "%+.1fs", saved / 1000f));
        if (requireActivity() instanceof Host host) host.applyDanmakuDisplay();
    }

    private PlayerManager player() {
        if (!(requireActivity() instanceof ControlDialog.Host host)) return null;
        PlayerManager player = host.playbackPlayer();
        return player == null || player.isReleased() ? null : player;
    }

    private void showSources() {
        if (requireActivity() instanceof OfflinePlayerActivity offline) {
            binding.sourceStatus.setText(offline.localDanmakuStatus());
            binding.matchEpisode.setVisibility(View.GONE);
            binding.sourcePreferences.setVisibility(View.GONE);
            binding.sourceChoose.setText("导入本集弹幕 XML");
            binding.sourceChoose.setOnClickListener(v -> localXml.launch(new String[]{"text/xml", "application/xml", "text/plain", "application/octet-stream"}));
            return;
        }
        boolean playback = requireActivity() instanceof ControlDialog.Host;
        binding.sourceChoose.setVisibility(playback ? View.VISIBLE : View.GONE);
        binding.matchEpisode.setVisibility(playback ? View.VISIBLE : View.GONE);
        binding.sourceStatus.setVisibility(playback ? View.VISIBLE : View.GONE);
        binding.sourceChoose.setOnClickListener(v -> {
            PlayerManager current = player();
            if (current != null) DanmakuDialog.create().player(current).show(requireActivity());
        });
        binding.matchEpisode.setOnClickListener(v -> {
            PlayerManager current = player();
            if (current != null) DanmakuSettingDialog.create().player(current).search(true).show(requireActivity());
        });
        if (playback) refreshSourceStatus();
        if (getChildFragmentManager().findFragmentById(R.id.sourcePreferences) == null)
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.sourcePreferences, SettingDanmakuFragment.newInstance()).commitNow();
    }

    public static String statusText(DanmakuStatus status){return switch(status.stage()){
        case MATCHING -> "正在匹配影片与集数";case AI_MATCHING -> "正在智能匹配";case RESTORING -> "正在恢复已选弹幕";
        case DOWNLOADING -> "正在加载弹幕"+(status.progress()>=0?" · "+status.progress()+"%":"");
        case READY -> "已加载 "+status.itemCount()+" 条弹幕";
        case FAILED -> switch(status.failure()){
            case DISABLED -> "自动加载已关闭，可手动选择来源";case NO_MATCH -> "未找到匹配结果，请核对影片和集数";
            case NETWORK, AI_NETWORK -> "网络连接失败，可重试匹配或导入本地弹幕";
            case ACCESS_DENIED, AI_ACCESS_DENIED -> "弹幕服务拒绝访问，请检查服务设置";
            case EMPTY_DOCUMENT -> "来源返回空弹幕，可更换来源";
            case INVALID_RESPONSE, AI_INVALID_RESPONSE -> "返回内容无法识别，可更换来源";
            default -> "弹幕加载失败，可重新选择来源或导入本地 XML";
        };
        default -> "尚未加载弹幕，可匹配影片或导入本地 XML";
    };}

    private void refreshSourceStatus() {
        if (binding == null) return;
        binding.sourceStatus.removeCallbacks(refreshStatus);
        if (binding.sourcePanel.getVisibility() != View.VISIBLE || !isResumed()) return;
        PlayerManager current = player();
        binding.sourceChoose.setEnabled(current != null);
        binding.matchEpisode.setEnabled(current != null && current.getMetadata() != null);
        if (current == null) binding.sourceStatus.setText("正在准备播放器");
        else {
            String name = current.getSelectedDanmaku().getName();
            if (name.contains("://") || name.startsWith("/")) name = "";
            binding.sourceStatus.setText(statusText(current.getDanmakuStatus())
                    + (name.isEmpty() ? "" : " · " + name));
        }
        binding.sourceStatus.postDelayed(refreshStatus, 1000);
    }

    private final Runnable refreshStatus = this::refreshSourceStatus;

    @Override public void onResume() {
        super.onResume();
        if (requireActivity() instanceof ControlDialog.Host) refreshSourceStatus();
    }

    @Override public void onViewStateRestored(@Nullable Bundle state) {
        super.onViewStateRestored(state);
        if (state != null) binding.tabGroup.check(state.getInt("tab", R.id.tabAppearance));
    }

    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        if (binding != null) state.putInt("tab", binding.tabGroup.getCheckedButtonId());
    }

    @Override public void onDestroyView() {
        binding.sourceStatus.removeCallbacks(refreshStatus);
        binding = null;
        panel = null;
        super.onDestroyView();
    }
}
