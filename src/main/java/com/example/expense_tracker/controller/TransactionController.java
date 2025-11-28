package com.example.expense_tracker.controller;

import com.example.expense_tracker.dto.TransactionRequest;
import com.example.expense_tracker.entity.Category;
import com.example.expense_tracker.entity.Transaction;
import com.example.expense_tracker.entity.TransactionType;
import com.example.expense_tracker.entity.User;
import com.example.expense_tracker.repository.CategoryRepository;
import com.example.expense_tracker.repository.TransactionRepository;
import com.example.expense_tracker.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/transactions")
@CrossOrigin(origins = "*") // biar gampang diakses Svelte nanti
public class TransactionController {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;

    public TransactionController(TransactionRepository transactionRepository,
                                 UserRepository userRepository,
                                 CategoryRepository categoryRepository) {
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
    }

    @GetMapping
    public Page<Transaction> getTransactions(
                @RequestParam Long userId,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                @RequestParam(defaultValue = "0") int page,
                @RequestParam(defaultValue = "10") int size,
                @RequestParam(defaultValue = "date") String sortBy,
                @RequestParam(defaultValue = "desc") String sortDir
        ) {
        Sort sort = sortDir.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();

        Pageable pageable = PageRequest.of(page, size, sort);

        if (from != null && to != null) {
                return transactionRepository.findByUserIdAndDateBetween(userId, from, to, pageable);
        } else {
                // kalau filter tanggal kosong, ambil semua transaksi user dengan paging
                return transactionRepository.findByUserId(userId, pageable);
        }
    }

    @PostMapping
    public ResponseEntity<Transaction> createTransaction(@Valid @RequestBody TransactionRequest request) {

        User user = userRepository.findById(request.getUserId()).orElseThrow();
        Category category = categoryRepository.findById(request.getCategoryId()).orElseThrow();

        Transaction t = new Transaction();
        t.setAmount(request.getAmount());
        t.setType(request.getType());
        t.setDate(request.getDate());
        t.setDescription(request.getDescription());
        t.setUser(user);
        t.setCategory(category);

        Transaction saved = transactionRepository.save(t);

        return ResponseEntity.ok(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Transaction> updateTransaction(
            @PathVariable Long id,
            @Valid @RequestBody TransactionRequest request
    ) {
        Transaction existing = transactionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));

        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));

        existing.setAmount(request.getAmount());
        existing.setType(request.getType());
        existing.setDate(request.getDate());
        existing.setDescription(request.getDescription());
        existing.setUser(user);
        existing.setCategory(category);

        Transaction saved = transactionRepository.save(existing);

        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransaction(@PathVariable Long id) {
        Transaction t = transactionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));

        transactionRepository.delete(t);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/export/excel")
    public void exportToExcel(
        @RequestParam Long userId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        HttpServletResponse response
    ) throws IOException {

        // ambil data transaksi (bisa pakai logika yang sama dengan GET /transactions)
        List<Transaction> list = transactionRepository.findAll().stream()
            .filter(t -> t.getUser() != null && t.getUser().getId().equals(userId))
            .filter(t -> from == null || !t.getDate().isBefore(from))
            .filter(t -> to == null || !t.getDate().isAfter(to))
            .sorted((a, b) -> b.getDate().compareTo(a.getDate()))
            .toList();

        // set header response
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=transactions.xlsx");

        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Transactions");

        int rowIdx = 0;

        // header
        Row header = sheet.createRow(rowIdx++);
        header.createCell(0).setCellValue("Tanggal");
        header.createCell(1).setCellValue("Deskripsi");
        header.createCell(2).setCellValue("Kategori");
        header.createCell(3).setCellValue("Tipe");
        header.createCell(4).setCellValue("Amount");

        // isi data
        for (Transaction t : list) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(t.getDate() != null ? t.getDate().toString() : "");
                row.createCell(1).setCellValue(t.getDescription() != null ? t.getDescription() : "");
                row.createCell(2).setCellValue(t.getCategory() != null ? t.getCategory().getName() : "");
                row.createCell(3).setCellValue(t.getType() != null ? t.getType().name() : "");
                row.createCell(4).setCellValue(
                        t.getAmount() != null ? t.getAmount().doubleValue() : 0.0
                );
        }

        // auto-size kolom
        for (int i = 0; i < 5; i++) {
                sheet.autoSizeColumn(i);
        }

        workbook.write(response.getOutputStream());
        workbook.close();
    }

   @PostMapping("/import/excel")
   public ResponseEntity<String> importFromExcel(
        @RequestParam Long userId,
        @RequestParam("file") MultipartFile file
   ) throws IOException {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        int count = 0;

        try (var is = file.getInputStream();
                var workbook = WorkbookFactory.create(is)) {

                Sheet sheet = workbook.getSheetAt(0);
                boolean first = true;

                for (Row row : sheet) {
                if (row == null) continue;

                if (first) {
                        // skip header
                        first = false;
                        continue;
                }

                Cell tanggalCell = row.getCell(0);
                if (tanggalCell == null) continue;

                // === TANGGAL ===
                LocalDate date;
                if (tanggalCell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(tanggalCell)) {
                        date = tanggalCell.getLocalDateTimeCellValue().toLocalDate();
                } else {
                        String dateStr = getCellString(tanggalCell);
                        if (dateStr == null || dateStr.isBlank()) continue;
                        date = LocalDate.parse(dateStr.trim()); // pastikan format YYYY-MM-DD
                }

                // === DESKRIPSI ===
                String descStr = getCellString(row.getCell(1));

                // === KATEGORI ID ===
                Cell kategoriCell = row.getCell(2);
                if (kategoriCell == null) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "KategoriId wajib diisi");
                }

                String kategoriIdStr = getCellString(kategoriCell);
                if (kategoriIdStr == null || kategoriIdStr.isBlank()) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "KategoriId tidak boleh kosong");
                }

                Long kategoriId;
                try {
                        kategoriId = Long.parseLong(kategoriIdStr.trim());
                } catch (NumberFormatException e) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "KategoriId harus angka: " + kategoriIdStr);
                }

                Category category = categoryRepository.findById(kategoriId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.BAD_REQUEST, "Kategori dengan ID " + kategoriId + " tidak ditemukan"
                        ));

                // opsional: pastikan kategori memang milik user tsb
                if (category.getUser() == null || !category.getUser().getId().equals(user.getId())) {
                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Kategori ID " + kategoriId + " bukan milik user yang mengimport"
                        );
                }

                // === TIPE: INCOME / EXPENSE ===
                String typeStr = getCellString(row.getCell(3));
                if (typeStr == null || typeStr.isBlank()) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipe transaksi wajib diisi (INCOME/EXPENSE)");
                }
                TransactionType type = TransactionType.valueOf(typeStr.trim().toUpperCase());

                // === AMOUNT ===
                Cell amountCell = row.getCell(4);
                double amountDouble = 0.0;
                if (amountCell != null) {
                        if (amountCell.getCellType() == CellType.NUMERIC) {
                        amountDouble = amountCell.getNumericCellValue();
                        } else {
                        String amountStr = getCellString(amountCell);
                        if (amountStr != null && !amountStr.isBlank()) {
                                amountDouble = Double.parseDouble(amountStr.trim());
                        }
                        }
                }

                Transaction t = new Transaction();
                t.setUser(user);
                t.setDate(date);
                t.setDescription(descStr);
                t.setType(type);
                t.setAmount(BigDecimal.valueOf(amountDouble));
                t.setCategory(category);

                transactionRepository.save(t);
                count++;
                }
        }

        return ResponseEntity.ok("Berhasil mengimport " + count + " transaksi.");
  }



    @GetMapping("/import/template")
    public void downloadImportTemplate(HttpServletResponse response) throws IOException {
        // Set header response
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=template_import_transaksi.xlsx");

        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Template Import");

        int rowIdx = 0;

        // Header
        Row header = sheet.createRow(rowIdx++);
        header.createCell(0).setCellValue("Tanggal");
        header.createCell(1).setCellValue("Deskripsi");
        header.createCell(2).setCellValue("Kategori");
        header.createCell(3).setCellValue("Tipe");
        header.createCell(4).setCellValue("Amount");

        // Baris contoh (optional, bisa dihapus kalau mau kosong total)
        Row example = sheet.createRow(rowIdx++);
        example.createCell(0).setCellValue("2025-11-26");      // format YYYY-MM-DD
        example.createCell(1).setCellValue("Makan siang");
        example.createCell(2).setCellValue(1);           // harus cocok dengan nama kategori user
        example.createCell(3).setCellValue("EXPENSE");         // INCOME atau EXPENSE
        example.createCell(4).setCellValue(50000);             // angka tanpa pemisah

        // Pesan panduan di baris bawah (optional)
        Row note = sheet.createRow(rowIdx + 1);
        note.createCell(0).setCellValue("Catatan:");
        note.createCell(1).setCellValue("Tanggal: YYYY-MM-DD, KategoriId ambil dari master kategori user, Tipe: INCOME/EXPENSE, Amount: angka.");

        // Auto size kolom
        for (int i = 0; i < 5; i++) {
                sheet.autoSizeColumn(i);
        }

        workbook.write(response.getOutputStream());
        workbook.close();
   }

   private String getCellString(Cell cell) {
        if (cell == null) return null;

        return switch (cell.getCellType()) {
                case STRING -> cell.getStringCellValue();
                case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                        yield cell.getLocalDateTimeCellValue().toLocalDate().toString();
                }
                double d = cell.getNumericCellValue();
                if (d == Math.floor(d)) {
                        yield String.valueOf((long) d);
                } else {
                        yield String.valueOf(d);
                }
                }
                case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
                case FORMULA -> cell.getCellFormula();
                default -> null;
        };
    }

    @GetMapping("/export/pdf")
    public void exportToPdf(
                @RequestParam Long userId,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                HttpServletResponse response
    ) throws IOException, DocumentException {

        List<Transaction> list = transactionRepository.findAll().stream()
                .filter(t -> t.getUser() != null && t.getUser().getId().equals(userId))
                .filter(t -> from == null || !t.getDate().isBefore(from))
                .filter(t -> to == null || !t.getDate().isAfter(to))
                .sorted((a, b) -> b.getDate().compareTo(a.getDate()))
                .toList();

        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=transactions.pdf");

        Document document = new Document(PageSize.A4.rotate());
        PdfWriter.getInstance(document, response.getOutputStream());

        document.open();

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14);
        Paragraph title = new Paragraph("Laporan Transaksi", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(10f);
        document.add(title);

        PdfPTable table = new PdfPTable(5);
        table.setWidthPercentage(100);

        String[] headers = { "Tanggal", "Deskripsi", "Kategori", "Tipe", "Amount" };
        for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h));
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                // cell.setBackgroundColor(new Color(230, 230, 230));
                table.addCell(cell);
        }

        for (Transaction t : list) {
                table.addCell(t.getDate() != null ? t.getDate().toString() : "");
                table.addCell(t.getDescription() != null ? t.getDescription() : "");
                table.addCell(t.getCategory() != null ? t.getCategory().getName() : "");
                table.addCell(t.getType() != null ? t.getType().name() : "");
                table.addCell(t.getAmount() != null ? t.getAmount().toPlainString() : "0");
        }

        document.add(table);
        document.close();
   }

}
