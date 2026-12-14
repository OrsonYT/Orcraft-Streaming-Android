package com.limelight.grid;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.limelight.PcView;
import com.limelight.R;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.PairingManager;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.utils.OrcraftPcCardPrefs;

import java.util.Collections;
import java.util.Comparator;

public class PcGridAdapter extends GenericGridAdapter<PcView.ComputerObject> {

    public PcGridAdapter(Context context, PreferenceConfiguration prefs) {
        super(context, getLayoutIdForPreferences(prefs));
    }

    private static int getLayoutIdForPreferences(PreferenceConfiguration prefs) {
        return R.layout.pc_grid_item;
    }

    public void updateLayoutWithPreferences(Context context, PreferenceConfiguration prefs) {
        // This will trigger the view to reload with the new layout
        setLayoutId(getLayoutIdForPreferences(prefs));
    }

    public void addComputer(PcView.ComputerObject computer) {
        itemList.add(computer);
        sortList();
    }

    private void sortList() {
        Collections.sort(itemList, new Comparator<PcView.ComputerObject>() {
            @Override
            public int compare(PcView.ComputerObject lhs, PcView.ComputerObject rhs) {
                String lName = OrcraftPcCardPrefs.getDisplayName(context, lhs.details);
                String rName = OrcraftPcCardPrefs.getDisplayName(context, rhs.details);
                return lName.toLowerCase().compareTo(rName.toLowerCase());
            }
        });
    }

    public boolean removeComputer(PcView.ComputerObject computer) {
        return itemList.remove(computer);
    }

    @Override
    public void populateView(View parentView, ImageView imgView, ProgressBar prgView, TextView txtView, ImageView overlayView, PcView.ComputerObject obj) {
        View cardContainer = parentView.findViewById(R.id.pc_card_container);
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

        // Load custom or preset wallpaper
        String uuid = obj.details.uuid;
        String wpValue = OrcraftPcCardPrefs.getWallpaper(context, uuid);
        Bitmap customBmp = OrcraftPcCardPrefs.loadCustomWallpaperBitmap(context, uuid, wpValue);
        if (customBmp != null) {
            imgView.setImageBitmap(customBmp);
        } else {
            imgView.setImageResource(OrcraftPcCardPrefs.getPresetDrawableRes(wpValue));
        }

        boolean isOnline = obj.details.state == ComputerDetails.State.ONLINE;
        boolean isUnpaired = isOnline && obj.details.pairState == PairingManager.PairState.NOT_PAIRED;
        boolean isOffline = obj.details.state == ComputerDetails.State.OFFLINE;
        boolean isUnknown = obj.details.state == ComputerDetails.State.UNKNOWN;

        imgView.setAlpha(isOnline ? 1.0f : 0.45f);
        prgView.setVisibility(isUnknown ? View.VISIBLE : View.INVISIBLE);

        // Display name (customizable)
        String displayName = OrcraftPcCardPrefs.getDisplayName(context, obj.details);
        txtView.setText(displayName);
        txtView.setAlpha(isOnline ? 1.0f : 0.72f);

        // Hardware specs subtitle
        TextView specsView = parentView.findViewById(R.id.pc_card_specs);
        if (specsView != null) {
            String specs = OrcraftPcCardPrefs.getSpecs(context, obj.details);
            if (specs.isEmpty()) {
                specs = isOffline ? "Hors ligne" : (isUnpaired ? "Appairage requis" : "Orcraft Host");
            }
            specsView.setText(specs);
            specsView.setAlpha(isOnline ? 0.85f : 0.55f);
        }

        // Top-left status badge
        TextView badgeView = parentView.findViewById(R.id.pc_card_badge);
        if (badgeView != null) {
            if (isOnline && !isUnpaired) {
                badgeView.setText("PC Connecté");
                badgeView.setAlpha(1.0f);
            } else if (isUnpaired) {
                badgeView.setText("Non appairé");
                badgeView.setAlpha(0.95f);
            } else if (isOffline) {
                badgeView.setText("Hors ligne");
                badgeView.setAlpha(0.75f);
            } else {
                badgeView.setText("Recherche...");
                badgeView.setAlpha(0.75f);
            }
        }

        // Status bar below the card
        View statusBar = parentView.findViewById(R.id.pc_status_bar);
        if (statusBar != null) {
            if (isOnline && !isUnpaired) {
                statusBar.setBackgroundResource(R.drawable.orcraft_pc_status_online);
            } else if (isUnpaired) {
                statusBar.setBackgroundResource(R.drawable.orcraft_pc_status_unpaired);
            } else {
                statusBar.setBackgroundResource(R.drawable.orcraft_pc_status_offline);
            }
        }

        // Center lock / offline icon
        if (isOffline) {
            overlayView.setImageResource(R.drawable.ic_pc_offline);
            overlayView.setAlpha(0.65f);
            overlayView.setVisibility(View.VISIBLE);
        } else if (isUnpaired) {
            overlayView.setImageResource(R.drawable.ic_lock);
            overlayView.setAlpha(0.95f);
            overlayView.setVisibility(View.VISIBLE);
        } else {
            overlayView.setVisibility(View.GONE);
        }
    }
}
