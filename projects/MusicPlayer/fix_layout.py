with open('/home/claude/MusicPlayer/app/src/main/res/layout/activity_main.xml', 'r') as f:
    content = f.read()

old_btns = '''    <!-- כפתורים -->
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

new_btns = '''    <!-- כפתור מועדפים בלבד — הגדרות נפתחות במקש אפשרויות פיזי -->
    <Button
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="⭐ מועדפים"
        android:textSize="14sp"
        android:onClick="openFavorites"
        android:background="#16213e"
        android:textColor="#ffffff"
        android:layout_margin="4dp"/>'''

content = content.replace(old_btns, new_btns)

# Update key map hint
content = content.replace(
    '5=▶⏸ 8=🔊 2=🔉 9=⏭ 7=⏮ 6=⏩ 4=⏪ 1=❤️ 3=⭐ | 0=חיפוש (שוב=ביטול)',
    '5=▶⏸  8=🔊  2=🔉  9=⏭  7=⏮  6=⏩  4=⏪  1=❤️  3=⭐  0=חיפוש  תפריט=הגדרות'
)

with open('/home/claude/MusicPlayer/app/src/main/res/layout/activity_main.xml', 'w') as f:
    f.write(content)
print("Done")