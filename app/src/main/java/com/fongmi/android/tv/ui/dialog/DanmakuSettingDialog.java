package com.fongmi.android.tv.ui.dialog;

import android.view.LayoutInflater;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.databinding.DialogDanmakuSettingBinding;
import com.fongmi.android.tv.player.PlayerManager;
import com.fongmi.android.tv.server.Server;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.KeyUtil;
import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.Util;
import com.google.android.material.bottomsheet.BottomSheetDialog;

public final class DanmakuSettingDialog {

    private static final float SIDE_SHEET_WIDTH_RATIO = 0.35f;
    private static final float BACKDROP_DIM_AMOUNT = 0.14f;
    private static final int GLASS_TINT_ALPHA = 89; // 35%
    private static final int LEGACY_BLUR_ALPHA = 102; // 40%, blended over the live activity

    private PlayerManager player;
    private boolean searchInitially;

    public static DanmakuSettingDialog create() {
        return new DanmakuSettingDialog();
    }

    public DanmakuSettingDialog player(PlayerManager player) {
        this.player = player;
        return this;
    }

    public DanmakuSettingDialog search(boolean value) {
        this.searchInitially = value;
        return this;
    }

    public interface DisplayHost {
        void showDanmakuDisplay();
    }

    public void show(FragmentActivity activity) {
        if (!searchInitially && activity instanceof DisplayHost host) {
            host.showDanmakuDisplay();
            return;
        }
        FragmentManager manager = activity.getSupportFragmentManager();
        if (activity.isFinishing() || activity.isDestroyed() || manager.isStateSaved()) return;
        for (Fragment fragment : manager.getFragments()) if (fragment instanceof BottomSheet || fragment instanceof SideSheet) return;
        PlayerManager target = resolvePlayer(player);
        if (Util.isFullscreenLand(activity) || Util.isLeanback()) new SideSheet(target, searchInitially).show(manager, null);
        else new BottomSheet(target, searchInitially).show(manager, null);
    }

    private static DialogDanmakuSettingBinding inflate(LayoutInflater inflater, ViewGroup container) {
        return DialogDanmakuSettingBinding.inflate(inflater, container, false);
    }

    private static PlayerManager resolvePlayer(PlayerManager preferred) {
        PlayerManager target = preferred;
        var service = Server.get().getService();
        if (target == null && service != null) target = service.player();
        return target;
    }

    public static final class BottomSheet extends BaseBottomSheetDialog {

        private DialogDanmakuSettingBinding binding;
        private final PlayerManager player;
        private final boolean searchInitially;
        private DanmakuSearchPanel searchPanel;
        private boolean searchVisible;

        public BottomSheet() { this(resolvePlayer(null), false); }

        BottomSheet(PlayerManager player, boolean searchInitially) {
            this.player = player;
            this.searchInitially = searchInitially;
        }

        @Override
        protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
            return binding = DanmakuSettingDialog.inflate(inflater, container);
        }

        @Override
        protected void initView() {
            // Let the sheet render its shell before wiring the large slider/chip hierarchy. On
            // low-power Android 9 projectors doing all of this inside the remote key callback made
            // the button appear unresponsive for several seconds.
            DanmakuSettingPanel settingPanel = new DanmakuSettingPanel(binding, player);
            binding.getRoot().post(settingPanel::bind);
            if (player != null && player.getMetadata() != null) {
                searchPanel = new DanmakuSearchPanel(binding.searchPane, player);
                searchPanel.bind();
            }
            binding.search.setOnClickListener(view -> showSearch());
            View.OnClickListener ai = view -> {
                if (getParentFragmentManager().findFragmentByTag("danmaku_ai") == null)
                    new DanmakuAiDialog().show(getParentFragmentManager(), "danmaku_ai");
            };
            binding.ai.setOnClickListener(ai);
            binding.searchPane.ai.setOnClickListener(ai);
            if (searchInitially) showSearch();
            else if (Util.isLeanback()) binding.search.requestFocus();
            bindBackNavigation();
        }

        private void showSearch() {
            if (searchPanel == null) {
                Notify.show(com.fongmi.android.tv.R.string.danmaku_search_no_playback);
                return;
            }
            binding.settingsPane.setVisibility(View.GONE);
            binding.searchDivider.setVisibility(View.GONE);
            searchVisible = true;
            searchPanel.show(true);
        }

        private void showSettings() {
            if (searchInitially && getActivity() instanceof DisplayHost) {
                dismiss();
                return;
            }
            if (searchPanel != null) searchPanel.hide();
            binding.searchDivider.setVisibility(View.GONE);
            binding.settingsPane.setVisibility(View.VISIBLE);
            searchVisible = false;
            if (Util.isLeanback()) binding.search.requestFocus();
        }

        private void bindBackNavigation() {
            requireDialog().setOnKeyListener((dialog, keyCode, event) -> {
                if (!searchVisible || !KeyUtil.isBackKey(event)) return false;
                if (event.getAction() == KeyEvent.ACTION_UP && !searchPanel.onBack()) showSettings();
                return true;
            });
        }

        @Override
        protected void setBehavior(BottomSheetDialog dialog) {
            super.setBehavior(dialog);
            FrameLayout sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) DialogGlass.setSurface(
                    dialog, sheet, 20, GLASS_TINT_ALPHA, LEGACY_BLUR_ALPHA);
            reduceBackdropDim();
        }

        private void reduceBackdropDim() {
            Window window = requireDialog().getWindow();
            if (window == null) return;
            WindowManager.LayoutParams params = window.getAttributes();
            params.dimAmount = BACKDROP_DIM_AMOUNT;
            window.setAttributes(params);
        }

        @Override
        public void onDestroyView() {
            if (searchPanel != null) searchPanel.destroy();
            super.onDestroyView();
        }
    }

    public static final class SideSheet extends BaseSideSheetDialog {

        private DialogDanmakuSettingBinding binding;
        private final PlayerManager player;
        private final boolean searchInitially;
        private DanmakuSearchPanel searchPanel;
        private boolean searchVisible;

        public SideSheet() { this(resolvePlayer(null), false); }

        SideSheet(PlayerManager player, boolean searchInitially) {
            this.player = player;
            this.searchInitially = searchInitially;
        }

        @Override
        protected int getWidth() {
            int width = ResUtil.getScreenWidth();
            if (!Util.isLeanback()) return Math.min(width, ResUtil.dp2px(480));
            return Math.round(width * SIDE_SHEET_WIDTH_RATIO);
        }

        @Override
        protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
            return binding = DanmakuSettingDialog.inflate(inflater, container);
        }

        @Override
        protected void initView() {
            DanmakuSettingPanel settingPanel = new DanmakuSettingPanel(binding, player);
            binding.getRoot().post(settingPanel::bind);
            if (player != null && player.getMetadata() != null) {
                searchPanel = new DanmakuSearchPanel(binding.searchPane, player);
                searchPanel.bind();
            }
            binding.search.setOnClickListener(view -> showSearch());
            View.OnClickListener ai = view -> {
                if (getParentFragmentManager().findFragmentByTag("danmaku_ai") == null)
                    new DanmakuAiDialog().show(getParentFragmentManager(), "danmaku_ai");
            };
            binding.ai.setOnClickListener(ai);
            binding.searchPane.ai.setOnClickListener(ai);
            if (searchInitially) showSearch();
            else if (Util.isLeanback()) binding.search.requestFocus();
            bindBackNavigation();
        }

        private void showSearch() {
            if (searchPanel == null) {
                Notify.show(com.fongmi.android.tv.R.string.danmaku_search_no_playback);
                return;
            }
            binding.settingsPane.setVisibility(View.GONE);
            binding.searchDivider.setVisibility(View.GONE);
            searchVisible = true;
            searchPanel.show(true);
        }

        private void showSettings() {
            if (searchInitially && getActivity() instanceof DisplayHost) {
                dismiss();
                return;
            }
            if (searchPanel != null) searchPanel.hide();
            binding.searchDivider.setVisibility(View.GONE);
            binding.settingsPane.setVisibility(View.VISIBLE);
            searchVisible = false;
            if (Util.isLeanback()) binding.search.requestFocus();
        }

        private void bindBackNavigation() {
            requireDialog().setOnKeyListener((dialog, keyCode, event) -> {
                if (!searchVisible || !KeyUtil.isBackKey(event)) return false;
                if (event.getAction() == KeyEvent.ACTION_UP && !searchPanel.onBack()) showSettings();
                return true;
            });
        }

        @Override
        public void onStart() {
            super.onStart();
            FrameLayout sheet = requireDialog().findViewById(com.google.android.material.R.id.m3_side_sheet);
            if (sheet != null) DialogGlass.setSurface(
                    requireDialog(), sheet, 18, GLASS_TINT_ALPHA, LEGACY_BLUR_ALPHA);
            binding.getRoot().post(() -> {
                if (binding != null) DialogGlass.applyCards(binding.getRoot());
            });
            Window window = requireDialog().getWindow();
            if (window == null) return;
            WindowManager.LayoutParams params = window.getAttributes();
            params.dimAmount = BACKDROP_DIM_AMOUNT;
            window.setAttributes(params);
        }

        @Override
        public void onDestroyView() {
            if (searchPanel != null) searchPanel.destroy();
            super.onDestroyView();
        }
    }
}
