// Copyright: All contributors to the Umple Project
// This file is made available subject to the open source license found at:
// https://umple.org/license
//
// Spreadsheet requirements for AI generation (issue #2578)
// Reads the spreadsheet a `req ID spreadsheet { URL }` points to, as .xlsx or CSV, and
// summarizes each sheet (columns, sample rows, formulas) for the AI.

const RequirementsSpreadsheet = {
  MAX_BYTES: 10 * 1024 * 1024,
  MAX_SHEETS: 20,
  MAX_COLUMNS: 40,
  SAMPLE_ROWS: 3,
  MAX_CELL_CHARS: 60,
  MAX_SUMMARY_CHARS: 15000,

  // The address to download: a Google Sheets link becomes its .xlsx export, which keeps the formulas
  downloadUrl(url) {
    const published = /^https:\/\/docs\.google\.com\/spreadsheets\/d\/e\/([\w-]+)/.exec(url);
    if (published) {
      return /[?&]output=(csv|tsv|xlsx)\b/.test(url) ? url
        : `https://docs.google.com/spreadsheets/d/e/${published[1]}/pub?output=xlsx`;
    }
    const sheet = /^https:\/\/docs\.google\.com\/spreadsheets\/d\/([\w-]+)/.exec(url);
    if (sheet) {
      return /\/export\?/.test(url) ? url : `https://docs.google.com/spreadsheets/d/${sheet[1]}/export?format=xlsx`;
    }
    return url;
  },

  // The requirements, with the summary of each spreadsheet as `contents`; throws an Error whose
  // message says which spreadsheet could not be read and why
  async attachContents(requirements, log = () => {}) {
    const result = [];
    for (const requirement of requirements) {
      if (requirement.language !== "spreadsheet") {
        result.push(requirement);
        continue;
      }
      log(`Reading spreadsheet ${requirement.id}...`);
      try {
        const sheets = await this.read((requirement.text || "").trim());
        log(`Read ${sheets.length} sheet${sheets.length === 1 ? "" : "s"} from spreadsheet ${requirement.id}.`);
        result.push({ ...requirement, contents: this.summarize(sheets) });
      } catch (error) {
        throw new Error(`Could not read spreadsheet ${requirement.id}: ${error.message}`);
      }
    }
    return result;
  },

  // The sheets of the spreadsheet at url: [{name, rows: [[{value, formula}]]}]
  async read(url) {
    if (!/^https?:\/\/\S+$/.test(url)) {
      throw new Error("its body must be only the http or https URL of the spreadsheet.");
    }
    let response;
    try {
      response = await fetch(this.downloadUrl(url), { credentials: "omit" });
    } catch (e) {
      throw new Error("the download was refused. A Google Sheet must be shared as 'Anyone with the link'; "
        + "any other site must allow UmpleOnline to download the file.");
    }
    if (!response.ok) {
      throw new Error(`the server answered ${response.status}. Check that the link is right and that the spreadsheet is shared.`);
    }
    const bytes = new Uint8Array(await response.arrayBuffer());
    return this.parse(bytes);
  },

  // .xlsx (a zip file) or CSV/TSV text
  async parse(bytes) {
    if (bytes.length > this.MAX_BYTES) {
      throw new Error(`the file is larger than ${this.MAX_BYTES / 1024 / 1024} MB.`);
    }
    if (bytes[0] === 0x50 && bytes[1] === 0x4b) return this.parseXlsx(bytes);
    const text = new TextDecoder("utf-8").decode(bytes).replace(/^﻿/, "");
    if (/^\s*</.test(text)) {
      throw new Error("the link gave a web page, not a spreadsheet. A Google Sheet must be shared as 'Anyone with the link'.");
    }
    return [{ name: "Sheet1", rows: this.parseCsv(text) }];
  },

  // Rows of cells from CSV, TSV or semicolon-separated text, with quoted values
  parseCsv(text) {
    const firstLine = text.split(/\r?\n/, 1)[0];
    const count = ch => firstLine.split(ch).length;
    const separator = [",", "\t", ";"].reduce((best, ch) => (count(ch) > count(best) ? ch : best), ",");
    const rows = [];
    let row = [];
    let value = "";
    let quoted = false;
    for (let i = 0; i < text.length; i++) {
      const ch = text[i];
      if (quoted) {
        if (ch === "\"" && text[i + 1] === "\"") { value += "\""; i++; }
        else if (ch === "\"") quoted = false;
        else value += ch;
      } else if (ch === "\"" && value === "") {
        quoted = true;
      } else if (ch === separator) {
        row.push({ value });
        value = "";
      } else if (ch === "\n" || ch === "\r") {
        if (ch === "\r" && text[i + 1] === "\n") i++;
        row.push({ value });
        rows.push(row);
        row = [];
        value = "";
      } else {
        value += ch;
      }
    }
    if (value !== "" || row.length > 0) {
      row.push({ value });
      rows.push(row);
    }
    return rows;
  },

  // The files of a zip archive, read through its central directory: Map of name -> {method, offset, size}
  readZipEntries(bytes) {
    const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
    let end = -1;
    for (let i = bytes.length - 22; i >= Math.max(0, bytes.length - 65557); i--) {
      if (view.getUint32(i, true) === 0x06054b50) { end = i; break; }
    }
    if (end < 0) throw new Error("the file is not a valid .xlsx spreadsheet.");
    const entries = new Map();
    const count = view.getUint16(end + 10, true);
    let p = view.getUint32(end + 16, true);
    for (let n = 0; n < count && view.getUint32(p, true) === 0x02014b50; n++) {
      const method = view.getUint16(p + 10, true);
      const size = view.getUint32(p + 20, true);
      const nameLength = view.getUint16(p + 28, true);
      const extraLength = view.getUint16(p + 30, true);
      const commentLength = view.getUint16(p + 32, true);
      const localHeader = view.getUint32(p + 42, true);
      const name = new TextDecoder("utf-8").decode(bytes.subarray(p + 46, p + 46 + nameLength));
      const dataStart = localHeader + 30 + view.getUint16(localHeader + 26, true) + view.getUint16(localHeader + 28, true);
      entries.set(name, { method, offset: dataStart, size });
      p += 46 + nameLength + extraLength + commentLength;
    }
    return entries;
  },

  // The text of one file in the zip archive, or null if it is not there
  async readZipText(bytes, entries, name) {
    const entry = entries.get(name);
    if (!entry) return null;
    const data = bytes.subarray(entry.offset, entry.offset + entry.size);
    if (entry.method === 0) return new TextDecoder("utf-8").decode(data);
    if (entry.method !== 8 || typeof DecompressionStream === "undefined") {
      throw new Error("the .xlsx file uses a compression this browser cannot read.");
    }
    const stream = new Blob([data]).stream().pipeThrough(new DecompressionStream("deflate-raw"));
    return new TextDecoder("utf-8").decode(await new Response(stream).arrayBuffer());
  },

  parseXml(text) {
    return new DOMParser().parseFromString(text, "application/xml");
  },

  // Elements by local name, whatever namespace prefix the file uses
  elements(node, name) {
    return Array.from(node.getElementsByTagNameNS("*", name));
  },

  // The value of an attribute by local name, e.g. r:id -> "id"
  attribute(element, localName) {
    const found = Array.from(element.attributes).find(a => a.localName === localName);
    return found ? found.value : null;
  },

  async parseXlsx(bytes) {
    const entries = this.readZipEntries(bytes);
    const workbookText = await this.readZipText(bytes, entries, "xl/workbook.xml");
    if (!workbookText) throw new Error("the file is not a valid .xlsx spreadsheet.");
    const workbook = this.parseXml(workbookText);

    // Sheet names and the files that hold them
    const targets = new Map();
    const relsText = await this.readZipText(bytes, entries, "xl/_rels/workbook.xml.rels");
    if (relsText) {
      this.elements(this.parseXml(relsText), "Relationship").forEach(rel => {
        const target = rel.getAttribute("Target") || "";
        targets.set(rel.getAttribute("Id"), target.startsWith("/") ? target.slice(1) : `xl/${target}`);
      });
    }

    const sharedStrings = [];
    const stringsText = await this.readZipText(bytes, entries, "xl/sharedStrings.xml");
    if (stringsText) {
      this.elements(this.parseXml(stringsText), "si").forEach(si => {
        sharedStrings.push(this.elements(si, "t").map(t => t.textContent).join(""));
      });
    }

    const dateStyles = this.findDateStyles(await this.readZipText(bytes, entries, "xl/styles.xml"));

    const sheets = [];
    for (const sheet of this.elements(workbook, "sheet").slice(0, this.MAX_SHEETS)) {
      const path = targets.get(this.attribute(sheet, "id"));
      const sheetText = path ? await this.readZipText(bytes, entries, path) : null;
      if (sheetText === null) continue;
      sheets.push({
        name: sheet.getAttribute("name") || `Sheet${sheets.length + 1}`,
        rows: this.readSheetRows(this.parseXml(sheetText), sharedStrings, dateStyles)
      });
    }
    return sheets;
  },

  // The cell styles (indexes into cellXfs) whose number format shows a date
  findDateStyles(stylesText) {
    const dateStyles = new Set();
    if (!stylesText) return dateStyles;
    const styles = this.parseXml(stylesText);
    const customDates = new Set();
    this.elements(styles, "numFmt").forEach(fmt => {
      const code = (fmt.getAttribute("formatCode") || "").replace(/"[^"]*"|\[[^\]]*\]/g, "");
      if (/[dy]/i.test(code)) customDates.add(Number(fmt.getAttribute("numFmtId")));
    });
    const cellXfs = this.elements(styles, "cellXfs")[0];
    if (!cellXfs) return dateStyles;
    this.elements(cellXfs, "xf").forEach((xf, index) => {
      const id = Number(xf.getAttribute("numFmtId") || 0);
      if ((id >= 14 && id <= 22) || (id >= 45 && id <= 47) || customDates.has(id)) dateStyles.add(index);
    });
    return dateStyles;
  },

  // Rows of {value, formula} cells; a shared formula is given the text of the cell that defines it
  readSheetRows(sheet, sharedStrings, dateStyles) {
    const rows = [];
    const sharedFormulas = new Map();
    this.elements(sheet, "row").forEach((rowElement, rowIndex) => {
      const rowNumber = Number(rowElement.getAttribute("r")) || rowIndex + 1;
      const row = [];
      this.elements(rowElement, "c").forEach((cell, cellIndex) => {
        const column = this.columnIndex(cell.getAttribute("r")) ?? cellIndex;
        if (column >= this.MAX_COLUMNS) return;
        const type = cell.getAttribute("t");
        const valueElement = this.elements(cell, "v")[0];
        let value = valueElement ? valueElement.textContent : "";
        if (type === "s") value = sharedStrings[Number(value)] ?? "";
        else if (type === "inlineStr") value = this.elements(cell, "t").map(t => t.textContent).join("");
        else if (type === "b") value = value === "1" ? "TRUE" : "FALSE";
        else if (value !== "" && (!type || type === "n") && dateStyles.has(Number(cell.getAttribute("s")))) value = this.excelDate(Number(value));

        let formula = null;
        const formulaElement = this.elements(cell, "f")[0];
        if (formulaElement) {
          const sharedIndex = formulaElement.getAttribute("si");
          formula = formulaElement.textContent || (sharedIndex !== null ? sharedFormulas.get(sharedIndex) : null) || null;
          if (sharedIndex !== null && formulaElement.textContent) sharedFormulas.set(sharedIndex, formulaElement.textContent);
          // Newer functions are stored with a prefix, e.g. _xlfn.XLOOKUP
          if (formula) formula = formula.replace(/_xl(fn|ws)\./g, "");
        }
        row[column] = { value, formula };
      });
      rows[rowNumber - 1] = row;
    });
    return Array.from(rows, row => Array.from(row || [], cell => cell || { value: "" }));
  },

  // "C12" -> 2
  columnIndex(reference) {
    const letters = /^([A-Z]+)\d*$/i.exec(reference || "");
    if (!letters) return null;
    return letters[1].toUpperCase().split("").reduce((n, ch) => n * 26 + ch.charCodeAt(0) - 64, 0) - 1;
  },

  // 2 -> "C"
  columnName(index) {
    let name = "";
    for (let n = index + 1; n > 0; n = Math.floor((n - 1) / 26)) name = String.fromCharCode(65 + (n - 1) % 26) + name;
    return name;
  },

  // An Excel date serial number as YYYY-MM-DD (with the time when there is one)
  excelDate(serial) {
    if (!isFinite(serial)) return String(serial);
    const date = new Date(Math.round((serial - 25569) * 86400000));
    const iso = date.toISOString();
    return serial % 1 === 0 ? iso.slice(0, 10) : iso.slice(0, 16).replace("T", " ");
  },

  // A text for the AI: for each sheet its columns, a few rows and the formula of each computed column
  summarize(sheets) {
    const short = text => {
      const oneLine = String(text).replace(/\s+/g, " ").trim();
      return oneLine.length > this.MAX_CELL_CHARS ? oneLine.slice(0, this.MAX_CELL_CHARS) + "..." : oneLine;
    };
    const isEmptyCell = cell => !cell || (String(cell.value).trim() === "" && !cell.formula);
    const isEmpty = row => !row || row.every(isEmptyCell);
    // Columns up to the last one that holds something; formatted but empty columns are left out
    const usedWidth = row => {
      for (let c = row.length - 1; c >= 0; c--) if (!isEmptyCell(row[c])) return c + 1;
      return 0;
    };
    const parts = [];
    for (const sheet of sheets) {
      const rows = sheet.rows.filter(row => !isEmpty(row));
      if (rows.length === 0) {
        parts.push(`Sheet "${sheet.name}": empty`);
        continue;
      }
      const header = rows[0];
      const data = rows.slice(1);
      const width = Math.min(this.MAX_COLUMNS, rows.reduce((max, row) => Math.max(max, usedWidth(row)), 0));
      const lines = [`Sheet "${sheet.name}" (${data.length} data row${data.length === 1 ? "" : "s"}, ${width} column${width === 1 ? "" : "s"})`];
      const columns = [];
      for (let c = 0; c < width; c++) {
        const name = header[c] ? short(header[c].value) : "";
        columns.push(`${this.columnName(c)}: ${name || "(no heading)"}`);
      }
      lines.push(`Columns: ${columns.join(" | ")}`);
      if (data.length > 0) {
        lines.push("Sample rows:");
        data.slice(0, this.SAMPLE_ROWS).forEach(row => {
          const cells = [];
          for (let c = 0; c < width; c++) cells.push(row[c] ? short(row[c].value) : "");
          lines.push(`  ${cells.join(" | ")}`);
        });
      }
      const formulas = [];
      for (let c = 0; c < width; c++) {
        const withFormula = data.find(row => row[c] && row[c].formula);
        if (withFormula) {
          const name = header[c] ? short(header[c].value) : "";
          formulas.push(`  ${this.columnName(c)}${name ? ` (${name})` : ""}: =${withFormula[c].formula}`);
        }
      }
      if (formulas.length > 0) lines.push("Formulas:", ...formulas);
      parts.push(lines.join("\n"));
    }
    const summary = parts.join("\n\n");
    return summary.length > this.MAX_SUMMARY_CHARS
      ? summary.slice(0, this.MAX_SUMMARY_CHARS) + "\n... (spreadsheet summary truncated)"
      : summary;
  }
};
