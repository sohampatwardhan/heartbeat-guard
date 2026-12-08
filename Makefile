# Local build helpers. CI runs the same builds.
SLIDES := slides
DIAGRAMS := $(wildcard $(SLIDES)/diagrams/*.mmd)
MERMAID_CONFIG := $(SLIDES)/.design-system/design-system/diagrams/mermaid-config.json

.PHONY: design-system slides pptx diagrams clean

# Fetch the shared design system at the commit pinned in design-system.lock.
design-system:
	bash scripts/fetch-design-system.sh

# Every slides/*.tex is a deck (proposal-review, later the final presentation, ...).
slides: design-system
	cd $(SLIDES) && for f in *.tex; do latexmk -xelatex -interaction=nonstopmode -halt-on-error $$f || exit 1; done

# PowerPoint versions: slides/pptx/<deck>.js builds slides/<deck>.pptx on the design system layouts.
pptx: design-system
	cd $(SLIDES) && npm install --no-audit --no-fund
	cd $(SLIDES) && for f in pptx/*.js; do node $$f || exit 1; done
	cd $(SLIDES) && for f in *.pptx; do python3 .design-system/design-system/powerpoint/postprocess.py $$f || exit 1; done

# Needs mermaid-cli (mmdc). The renders (PDF for Beamer, PNG for PowerPoint) are committed.
diagrams: design-system
	for f in $(DIAGRAMS); do \
		mmdc -q -b "#E4E7ED" -c $(MERMAID_CONFIG) -i $$f -o $${f%.mmd}.pdf; \
		mmdc -q -b transparent -s 3 -c $(MERMAID_CONFIG) -i $$f -o $${f%.mmd}.png; \
	done

clean:
	cd $(SLIDES) && for f in *.tex; do latexmk -c $$f; done
