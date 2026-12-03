'use client';

import { Children, isValidElement, useState, type ReactNode } from 'react';

type CodeTabsProps = {
  labels: string[];
  children: ReactNode;
};

export function CodeTabs({ labels, children }: CodeTabsProps) {
  const panes = Children.toArray(children).filter(isValidElement);
  const [selected, setSelected] = useState(0);
  const current = Math.min(selected, Math.max(panes.length - 1, 0));

  return (
    <div className="code-tabs">
      <div className="code-tabs-bar" role="tablist" aria-label="Code sample">
        {labels.map((label, index) => (
          <button key={label} type="button" role="tab" aria-selected={index === current} onClick={() => setSelected(index)}>
            {label}
          </button>
        ))}
      </div>
      {panes.map((pane, index) => (
        <div key={labels[index] ?? index} role="tabpanel" hidden={index !== current}>
          {pane}
        </div>
      ))}
    </div>
  );
}
