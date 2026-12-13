package com.user.smsgroups;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

public class MessageAdapter extends ArrayAdapter<Message> {

    public MessageAdapter(Context context, List<Message> messages) {
        super(context, 0, messages);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_message, parent, false);
        }
        Message m = getItem(position);

        LinearLayout rowContainer = convertView.findViewById(R.id.rowContainer);
        TextView txtSender = convertView.findViewById(R.id.txtSenderName);
        TextView txtBody = convertView.findViewById(R.id.txtMessageBody);

        txtSender.setText(m.senderName);
        txtBody.setText(m.body);

        if (m.isMine) {
            rowContainer.setGravity(Gravity.END);
            txtSender.setVisibility(View.GONE);
            txtBody.setBackgroundColor(getContext().getResources().getColor(R.color.bubbleMine));
        } else {
            rowContainer.setGravity(Gravity.START);
            txtSender.setVisibility(View.VISIBLE);
            txtBody.setBackgroundColor(getContext().getResources().getColor(R.color.bubbleOther));
        }

        return convertView;
    }
}
