#!/usr/bin/env bash
# Compiles the Markdown documentation set into a single Word (.docx) and PDF.
# Requires: pandoc (and wkhtmltopdf for the PDF).
set -e
cd "$(dirname "$0")"

OUT_BASE="Microservices-System-Design-Guide"
TITLE="Microservices Architecture & System Design"
SUBTITLE="A Trainer's Complete Guide"

# Documents in reading order.
FILES=(
  architecture/ARCHITECTURE.md
  architecture/SCALING.md
  concepts/API_GATEWAY.md
  concepts/FAULT_TOLERANCE.md
  concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md
  concepts/CORE_TOPICS.md
  SYSTEM_DESIGN_QA.md
  RUNNING.md
  REFERENCES.md
)

# Title-page + metadata block for pandoc.
cat > .combined.md <<EOF
---
title: "$TITLE"
subtitle: "$SUBTITLE"
date: "$(date +%Y-%m-%d)"
toc: true
toc-depth: 2
geometry: margin=2cm
---

EOF

# Concatenate documents; each begins with an H1 so sections are clearly delineated.
for f in "${FILES[@]}"; do
  echo "" >> .combined.md
  cat "$f" >> .combined.md
  echo -e "\n\n" >> .combined.md
done

echo "==> Building $OUT_BASE.docx"
pandoc .combined.md -o "$OUT_BASE.docx" --toc --toc-depth=2

echo "==> Building $OUT_BASE.pdf"
pandoc .combined.md -o "$OUT_BASE.pdf" --toc --toc-depth=2 --pdf-engine=wkhtmltopdf \
  -V margin-top=18 -V margin-bottom=18 -V margin-left=18 -V margin-right=18 || \
  echo "PDF build skipped (no working PDF engine)."

rm -f .combined.md
echo "Done: $OUT_BASE.docx, $OUT_BASE.pdf"
