package com.limelight.grid;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.limelight.AppView;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.grid.assets.CachedAppAssetLoader;
import com.limelight.grid.assets.DiskAssetLoader;
import com.limelight.grid.assets.MemoryAssetLoader;
import com.limelight.grid.assets.NetworkAssetLoader;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.utils.OrcraftPcCardPrefs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@SuppressWarnings("unchecked")
public class AppGridAdapter extends GenericGridAdapter<AppView.AppObject> {
    private static final int ART_WIDTH_PX = 300;
    private static final int SMALL_WIDTH_DP = 100;
    private static final int LARGE_WIDTH_DP = 150;

    private final ComputerDetails computer;
    private final String uniqueId;
    private final boolean showHiddenApps;

    private CachedAppAssetLoader loader;
    private Set<Integer> hiddenAppIds = new HashSet<>();
    private Set<Integer> pinnedAppIds = new HashSet<>();
    private String searchFilter = "";
    private ArrayList<AppView.AppObject> allApps = new ArrayList<>();

    public AppGridAdapter(Context context, PreferenceConfiguration prefs, ComputerDetails computer, String uniqueId, boolean showHiddenApps) {
        super(context, getLayoutIdForPreferences(prefs));

        this.computer = computer;
        this.uniqueId = uniqueId;
        this.showHiddenApps = showHiddenApps;
        this.pinnedAppIds = OrcraftPcCardPrefs.getPinnedAppIds(context, computer.uuid);

        updateLayoutWithPreferences(context, prefs);
    }

    public void setSearchFilter(String filter) {
        this.searchFilter = filter != null ? filter.trim().toLowerCase() : "";
        rebuildVisibleList();
    }

    public void setAppPinned(int appId, boolean pinned) {
        OrcraftPcCardPrefs.setAppPinned(context, computer.uuid, appId, pinned);
        this.pinnedAppIds = OrcraftPcCardPrefs.getPinnedAppIds(context, computer.uuid);
        rebuildVisibleList();
    }

    public boolean isAppPinned(int appId) {
        return pinnedAppIds.contains(appId);
    }

    private void rebuildVisibleList() {
        itemList.clear();
        for (AppView.AppObject app : allApps) {
            if (!app.isHidden || showHiddenApps) {
                if (searchFilter.isEmpty() ||
                        app.app.getAppName().toLowerCase().contains(searchFilter)) {
                    itemList.add(app);
                }
            }
        }
        sortList(itemList);
        notifyDataSetChanged();
    }

    public void updateHiddenApps(Set<Integer> newHiddenAppIds, boolean hideImmediately) {
        this.hiddenAppIds.clear();
        this.hiddenAppIds.addAll(newHiddenAppIds);

        if (hideImmediately) {
            // Reconstruct the itemList with the new hidden app set
            itemList.clear();
            for (AppView.AppObject app : allApps) {
                app.isHidden = hiddenAppIds.contains(app.app.getAppId());

                if (!app.isHidden || showHiddenApps) {
                    itemList.add(app);
                }
            }
        }
        else {
            // Just update the isHidden state to show the correct UI indication
            for (AppView.AppObject app : allApps) {
                app.isHidden = hiddenAppIds.contains(app.app.getAppId());
            }
        }

        notifyDataSetChanged();
    }

    private static int getLayoutIdForPreferences(PreferenceConfiguration prefs) {
        if (prefs.smallIconMode) {
            return R.layout.app_grid_item_small;
        }
        else {
            return R.layout.app_grid_item;
        }
    }

    public void updateLayoutWithPreferences(Context context, PreferenceConfiguration prefs) {
        int dpi = context.getResources().getDisplayMetrics().densityDpi;
        int dp;

        if (prefs.smallIconMode) {
            dp = SMALL_WIDTH_DP;
        }
        else {
            dp = LARGE_WIDTH_DP;
        }

        double scalingDivisor = ART_WIDTH_PX / (dp * (dpi / 160.0));
        if (scalingDivisor < 1.0) {
            // We don't want to make them bigger before draw-time
            scalingDivisor = 1.0;
        }
        LimeLog.info("Art scaling divisor: " + scalingDivisor);

        if (loader != null) {
            // Cancel operations on the old loader
            cancelQueuedOperations();
        }

        this.loader = new CachedAppAssetLoader(computer, scalingDivisor,
                new NetworkAssetLoader(context, uniqueId),
                new MemoryAssetLoader(),
                new DiskAssetLoader(context),
                BitmapFactory.decodeResource(context.getResources(), R.drawable.no_app_image));

        // This will trigger the view to reload with the new layout
        setLayoutId(getLayoutIdForPreferences(prefs));
    }

    public void cancelQueuedOperations() {
        loader.cancelForegroundLoads();
        loader.cancelBackgroundLoads();
        loader.freeCacheMemory();
    }

    private void sortList(List<AppView.AppObject> list) {
        Collections.sort(list, new Comparator<AppView.AppObject>() {
            @Override
            public int compare(AppView.AppObject lhs, AppView.AppObject rhs) {
                boolean lPin = pinnedAppIds.contains(lhs.app.getAppId());
                boolean rPin = pinnedAppIds.contains(rhs.app.getAppId());
                if (lPin != rPin) {
                    return lPin ? -1 : 1;
                }
                return lhs.app.getAppName().toLowerCase().compareTo(rhs.app.getAppName().toLowerCase());
            }
        });
    }

    public void addApp(AppView.AppObject app) {
        // Update hidden state
        app.isHidden = hiddenAppIds.contains(app.app.getAppId());

        // Always add the app to the all apps list
        allApps.add(app);
        sortList(allApps);

        // Add the app to the adapter data if it's not hidden and matches search
        if ((showHiddenApps || !app.isHidden) &&
                (searchFilter.isEmpty() || app.app.getAppName().toLowerCase().contains(searchFilter))) {
            // Queue a request to fetch this bitmap into cache
            loader.queueCacheLoad(app.app);

            // Add the app to our sorted list
            itemList.add(app);
            sortList(itemList);
        }
    }

    public void removeApp(AppView.AppObject app) {
        itemList.remove(app);
        allApps.remove(app);
    }

    @Override
    public void clear() {
        super.clear();
        allApps.clear();
    }

    @Override
    public void populateView(View parentView, ImageView imgView, ProgressBar prgView, TextView txtView, ImageView overlayView, AppView.AppObject obj) {
        View cardContainer = parentView.findViewById(R.id.app_card_container);
        if (cardContainer != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            if (cardContainer.getTag() == null) {
                final float radiusPx = 14f * context.getResources().getDisplayMetrics().density;
                cardContainer.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
                    }
                });
                cardContainer.setClipToOutline(true);
                cardContainer.setTag(Boolean.TRUE);
            }
        }

        boolean isDesktop = OrcraftPcCardPrefs.isDesktopAppName(obj.app.getAppName());
        if (isDesktop && cardContainer != null) {
            // Use the PC's custom or preset wallpaper for the Desktop card
            String wpValue = OrcraftPcCardPrefs.getWallpaper(context, computer.uuid);
            Bitmap customBmp = OrcraftPcCardPrefs.loadCustomWallpaperBitmap(context, computer.uuid, wpValue);
            if (customBmp != null) {
                imgView.setImageBitmap(customBmp);
            } else {
                imgView.setImageResource(OrcraftPcCardPrefs.getPresetDrawableRes(wpValue));
            }
            txtView.setText(obj.app.getAppName());
            txtView.setVisibility(View.VISIBLE);
        } else {
            // Let the cached asset loader handle regular box art
            loader.populateImageView(obj.app, imgView, txtView);
            if (cardContainer != null) {
                txtView.setText(obj.app.getAppName());
                txtView.setVisibility(View.VISIBLE);
            }
        }

        // Top-left badge ("En cours" in green or "Bureau Windows")
        TextView badgeView = parentView.findViewById(R.id.app_card_badge);
        if (badgeView != null) {
            if (obj.isRunning) {
                badgeView.setText("● En cours");
                badgeView.setBackgroundResource(R.drawable.orcraft_app_running_badge_bg);
                badgeView.setVisibility(View.VISIBLE);
            } else if (isDesktop) {
                badgeView.setText("Bureau Windows");
                badgeView.setBackgroundResource(R.drawable.orcraft_pc_badge_bg);
                badgeView.setVisibility(View.VISIBLE);
            } else {
                badgeView.setVisibility(View.GONE);
            }
        }

        // Top-right favorite star badge
        TextView starView = parentView.findViewById(R.id.app_card_star);
        if (starView != null) {
            starView.setVisibility(pinnedAppIds.contains(obj.app.getAppId()) ? View.VISIBLE : View.GONE);
        }

        if (obj.isRunning) {
            // Show the play button overlay
            overlayView.setImageResource(R.drawable.ic_play);
            overlayView.setVisibility(View.VISIBLE);
        }
        else {
            overlayView.setVisibility(View.GONE);
        }

        if (obj.isHidden) {
            parentView.setAlpha(0.40f);
        }
        else {
            parentView.setAlpha(1.0f);
        }
    }
}
