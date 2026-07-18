from dataclasses import dataclass
from pathlib import Path

from docx import Document as DocxDocument
from pypdf import PdfReader


@dataclass(frozen=True)
class ExtractedSection:
    text: str
    page_number: int | None = None


class FileReader:
    @staticmethod
    def _read_text(path: Path) -> str:
        raw = path.read_bytes()
        for encoding in ("utf-8-sig", "utf-8", "gb18030"):
            try:
                return raw.decode(encoding)
            except UnicodeDecodeError:
                continue
        return raw.decode("utf-8", errors="replace")

    @staticmethod
    def _extract_pdf(path: Path) -> list[ExtractedSection]:
        sections: list[ExtractedSection] = []
        pypdf_error: Exception | None = None
        try:
            reader = PdfReader(str(path))
            if reader.is_encrypted:
                decrypt_result = reader.decrypt("")
                if decrypt_result == 0:
                    raise ValueError("PDF 已加密，无法读取；请先移除密码后重新上传")
            sections = [
                ExtractedSection((page.extract_text() or "").strip(), page_number=index)
                for index, page in enumerate(reader.pages, start=1)
            ]
        except Exception as exc:
            pypdf_error = exc

        # PyMuPDF 对中文字体、部分 PPT 导出的 PDF 和损坏交叉引用表更稳健。
        if not sections or sum(len(item.text) for item in sections) < 10:
            try:
                # 延迟导入，避免普通 TXT/DOCX/PDF 路径承担 PyMuPDF 的启动内存。
                import fitz
                with fitz.open(str(path)) as document:
                    if document.needs_pass:
                        raise ValueError("PDF 已加密，无法读取；请先移除密码后重新上传")
                    sections = [
                        ExtractedSection(page.get_text("text").strip(), page_number=index)
                        for index, page in enumerate(document, start=1)
                    ]
            except Exception as fallback_error:
                detail = str(pypdf_error or fallback_error).strip()
                raise ValueError(f"PDF 解析失败：{detail or '文件可能损坏或不受支持'}") from fallback_error

        if sum(len(item.text) for item in sections) < 10:
            raise ValueError("PDF 未提取到可检索文字；如果是扫描件，请先进行 OCR 后重新上传")
        return sections

    @staticmethod
    def extract_sections(file_path: str) -> list[ExtractedSection]:
        path = Path(file_path)
        suffix = path.suffix.lower()

        if suffix in {".txt", ".md"}:
            return [ExtractedSection(FileReader._read_text(path))]
        if suffix == ".pdf":
            return FileReader._extract_pdf(path)
        if suffix == ".docx":
            document = DocxDocument(str(path))
            blocks = [paragraph.text for paragraph in document.paragraphs if paragraph.text.strip()]
            for table in document.tables:
                for row in table.rows:
                    line = "\t".join(cell.text.strip() for cell in row.cells)
                    if line.strip():
                        blocks.append(line)
            return [ExtractedSection("\n".join(blocks))]
        raise ValueError(f"不支持的文件格式: {suffix}")

    @staticmethod
    def extract(file_path: str) -> str:
        return "\n\n".join(section.text for section in FileReader.extract_sections(file_path))


file_reader = FileReader()
