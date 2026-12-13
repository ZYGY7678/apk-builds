with open('/home/claude/MusicPlayer/app/src/main/res/layout/activity_main.xml', 'r') as f:
    content = f.read()

old_buttons = '''    <!-- כפתורים -->
    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:padding="4dp">

        <Button
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="⚙️"
            android:textSize="16sp"
            android:onClick="openSettings"
            android:background="#16213e"
            android:textColor="#ffffff"
            android:layout_margin="2dp"/>

        <Button
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="⭐"
            android:textSize="16sp"
            android:onClick="openFavorites"
            android:background="#16213e"
            android:textColor="#ffffff"
            android:layout_margin="2dp"/>
    </LinearLayout>'''

new_buttons = '''    <!-- כפתורים -->
    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:padding="4dp">

        <Button
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="⚙️ אפשרויות"
            android:textSize="13sp"
            android:onClick="openSettings"
            android:background="#e94560"
            android:textColor="#ffffff"
            android:layout_margin="2dp"/>

        <Button
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="⭐ מועדפים"
            android:textSize="13sp"
            android:onClick="openFavorites"
            android:background="#16213e"
            android:textColor="#ffffff"
            android:layout_margin="2dp"/>
    </LinearLayout>'''

content = content.replace(old_buttons, new_buttons)

with open('/home/claude/MusicPlayer/app/src/main/res/layout/activity_main.xml', 'w') as f:
    f.write(content)
print("Done")