@echo off
chcp 65001 >nul
python -c "import playwright" 2>nul || (pip install playwright && python -m playwright install chromium)
python app.py
pause