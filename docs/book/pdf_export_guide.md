# Appendix: PDF Export Guide
## Lampiran: Panduan Ekspor PDF

---

### How to Download and Convert the Book to PDF
**[EN]** Since this book is written in structured Markdown (`BOOK.md` and `docs/book/`), you can easily download it from GitHub and convert it into a professional PDF document using standard tools:
1. **VS Code**: Install the *Markdown PDF* extension, open `BOOK.md`, right-click, and select **Markdown PDF: Export (PDF)**.
2. **Pandoc (CLI)**: Run the following command in your terminal:
   ```bash
   pandoc BOOK.md docs/book/*.md -o SeisRTTV_User_Manual.pdf --pdf-engine=xelatex
   ```

**[ID]** Karena buku ini ditulis dalam format Markdown terstruktur (`BOOK.md` dan `docs/book/`), Anda dapat dengan mudah mengunduhnya dari GitHub dan mengonversikannya menjadi dokumen PDF profesional menggunakan alat standar:
1. **VS Code**: Instal ekstensi *Markdown PDF*, buka `BOOK.md`, klik kanan, dan pilih **Markdown PDF: Export (PDF)**.
2. **Pandoc (CLI)**: Jalankan perintah berikut di terminal Anda:
   ```bash
   pandoc BOOK.md docs/book/*.md -o SeisRTTV_User_Manual.pdf --pdf-engine=xelatex
   ```
