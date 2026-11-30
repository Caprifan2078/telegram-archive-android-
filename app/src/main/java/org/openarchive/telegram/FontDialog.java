package org.openarchive.telegram;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
/** Retains the app-wide chosen typography in dialog titles, actions and custom dialog layouts. */
final class FontDialog extends Dialog {
    FontDialog(Context c){super(c);}
    FontDialog(Context c,int theme){super(c,theme);}
    @Override public void show(){super.show();FontStyler.bind(this);}
    /** Theme all app-owned alert actions consistently; keep system document providers intact. */
    static void decorate(AlertDialog dialog){
        ViewerPalette palette=ViewerUi.palette(dialog.getContext());
        for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){
            android.widget.Button b=dialog.getButton(which);
            if(b==null)continue;
            ViewerUi.styleButton(b,which==AlertDialog.BUTTON_POSITIVE?palette.chip:palette.surface,
                which==AlertDialog.BUTTON_POSITIVE?palette.accent:palette.text,palette.light);
            b.setPadding(ViewerUi.dp(b.getContext(),12),0,ViewerUi.dp(b.getContext(),12),0);
        }
        FontStyler.bind(dialog);
    }
    static void date(Context c,android.app.DatePickerDialog.OnDateSetListener listener,int year,int month,int day){
        android.app.DatePickerDialog picker=new android.app.DatePickerDialog(c,Builder.themeFor(c),listener,year,month,day);
        picker.show();decorate(picker);
    }
    static final String CHOICE_LABEL_TAG="archive-choice-label";
    static final class Builder extends AlertDialog.Builder {
        private final Context context;
        private AlertDialog activeDialog;
        Builder(Context c){super(c,themeFor(c));context=c;}
        static int themeFor(Context c){int index=ViewerUi.themeIndex(c);return index==2?R.style.ArchiveAlertDialogLight:index==1?R.style.ArchiveAlertDialogGraphite:R.style.ArchiveAlertDialog;}
        Builder(Context c,int theme){super(c,theme);context=c;}
        @Override public Builder setItems(CharSequence[] items,DialogInterface.OnClickListener listener){installList(items,0,-1,listener,null,null);return this;}
        @Override public Builder setItems(int itemsId,DialogInterface.OnClickListener listener){return setItems(context.getResources().getTextArray(itemsId),listener);}
        @Override public Builder setSingleChoiceItems(CharSequence[] items,int checkedItem,DialogInterface.OnClickListener listener){installList(items,1,checkedItem,listener,null,null);return this;}
        @Override public Builder setSingleChoiceItems(int itemsId,int checkedItem,DialogInterface.OnClickListener listener){return setSingleChoiceItems(context.getResources().getTextArray(itemsId),checkedItem,listener);}
        @Override public Builder setMultiChoiceItems(CharSequence[] items,boolean[] checkedItems,DialogInterface.OnMultiChoiceClickListener listener){installList(items,2,-1,null,listener,checkedItems);return this;}
        @Override public Builder setMultiChoiceItems(int itemsId,boolean[] checkedItems,DialogInterface.OnMultiChoiceClickListener listener){return setMultiChoiceItems(context.getResources().getTextArray(itemsId),checkedItems,listener);}
        private int dp(int value){return ViewerUi.dp(context,value);}
        private void installList(CharSequence[] supplied,int mode,int initial,DialogInterface.OnClickListener single,
                DialogInterface.OnMultiChoiceClickListener multi,boolean[] external){
            final CharSequence[] items=supplied==null?new CharSequence[0]:supplied.clone();
            final ViewerPalette palette=ViewerUi.palette(context);
            LinearLayout root=new LinearLayout(context);root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(8),dp(5),dp(8),dp(8));root.setBackgroundColor(Color.TRANSPARENT);
            ScrollView scroll=new ScrollView(context);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(false);
            LinearLayout rows=new LinearLayout(context);rows.setOrientation(LinearLayout.VERTICAL);rows.setPadding(dp(2),dp(2),dp(2),dp(2));scroll.addView(rows);
            int height=items.length==0?dp(58):Math.min(dp(420),Math.max(dp(58),dp(items.length*60)));
            root.addView(scroll,new LinearLayout.LayoutParams(-1,height));
            if(items.length==0){TextView empty=new TextView(context);empty.setText("Нет доступных вариантов");empty.setTextColor(palette.muted);empty.setTextSize(14);empty.setGravity(Gravity.CENTER);empty.setMinHeight(dp(54));rows.addView(empty,new LinearLayout.LayoutParams(-1,-2));}
            final int[] selected={initial>=0&&initial<items.length?initial:-1};
            final java.util.ArrayList<View> choiceRows=new java.util.ArrayList<>();
            final java.util.ArrayList<TextView> indicators=new java.util.ArrayList<>();
            for(int i=0;i<items.length;i++){
                final int index=i;final String label=String.valueOf(items[i]);
                LinearLayout row=new LinearLayout(context);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(14),dp(8),dp(14),dp(8));row.setMinimumHeight(dp(54));
                row.setBackground(ViewerUi.control(context,mode==1&&selected[0]==i?palette.chip:palette.surface,14,palette.light));
                LinearLayout.LayoutParams rowParams=new LinearLayout.LayoutParams(-1,-2);rowParams.bottomMargin=dp(6);
                rows.addView(row,rowParams);row.setFocusable(true);row.setContentDescription(label);
                if(mode==2){
                    CheckBox check=new CheckBox(context);check.setText(items[i]);check.setTextSize(15);check.setTextColor(palette.text);
                    check.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));check.setButtonTintList(ColorStateList.valueOf(palette.accent));
                    check.setMinHeight(dp(48));check.setPadding(dp(4),dp(5),dp(4),dp(5));
                    check.setChecked(external!=null&&i<external.length&&external[i]);
                    check.setOnCheckedChangeListener((button,checked)->{if(external!=null&&index<external.length)external[index]=checked;if(multi!=null&&activeDialog!=null)multi.onClick(activeDialog,index,checked);});
                    row.addView(check,new LinearLayout.LayoutParams(-1,-2));row.setOnClickListener(v->check.setChecked(!check.isChecked()));
                }else{
                    TextView title=new TextView(context);title.setText(items[i]);title.setTextColor(palette.text);title.setTextSize(15);
                    title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));title.setGravity(Gravity.CENTER_VERTICAL);
                    title.setMaxLines(3);title.setEllipsize(TextUtils.TruncateAt.END);title.setTag(CHOICE_LABEL_TAG);row.addView(title,new LinearLayout.LayoutParams(0,-2,1f));
                    TextView marker=new TextView(context);marker.setGravity(Gravity.CENTER);marker.setTextSize(mode==1?18:22);
                    if(mode==1){marker.setText(selected[0]==i?"●":"○");marker.setTextColor(selected[0]==i?palette.accent:palette.muted);indicators.add(marker);choiceRows.add(row);}
                    else{marker.setText("›");marker.setTextColor(palette.accent);}
                    LinearLayout.LayoutParams markerParams=new LinearLayout.LayoutParams(dp(26),dp(32));markerParams.leftMargin=dp(8);row.addView(marker,markerParams);
                    if(mode==1)row.setOnClickListener(v->{selected[0]=index;for(int n=0;n<choiceRows.size();n++){boolean active=n==selected[0];choiceRows.get(n).setBackground(ViewerUi.control(context,active?palette.chip:palette.surface,14,palette.light));indicators.get(n).setText(active?"●":"○");indicators.get(n).setTextColor(active?palette.accent:palette.muted);}if(single!=null&&activeDialog!=null)single.onClick(activeDialog,index);});
                    else row.setOnClickListener(v->{AlertDialog dialog=activeDialog;if(single!=null&&dialog!=null)single.onClick(dialog,index);if(dialog!=null&&dialog.isShowing())dialog.dismiss();});
                    // Accessibility and direct text taps must dispatch exactly the same action.
                    title.setOnClickListener(v->row.performClick());
                    marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                }
            }
            super.setView(root);
        }
        @Override public AlertDialog create(){AlertDialog dialog=super.create();activeDialog=dialog;dialog.setOnShowListener(ignored->decorate(dialog));return dialog;}
        @Override public AlertDialog show(){AlertDialog dialog=create();dialog.show();return dialog;}
    }
}
