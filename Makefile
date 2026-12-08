# Local build helpers. CI runs the same LaTeX build.
SLIDES := slides
DIAGRAMS := $(wildcard $(SLIDES)/diagrams/*.mmd)

.PHONY: slides diagrams clean

slides:
	cd $(SLIDES) && latexmk -xelatex -interaction=nonstopmode -halt-on-error proposal-review.tex

# Needs mermaid-cli (mmdc). The rendered PDFs are committed, so CI does not need it.
diagrams:
	for f in $(DIAGRAMS); do mmdc -q -b "#0B1F4B" -c $(SLIDES)/diagrams/mermaid-config.json -i $$f -o $${f%.mmd}.pdf; done

clean:
	cd $(SLIDES) && latexmk -c
