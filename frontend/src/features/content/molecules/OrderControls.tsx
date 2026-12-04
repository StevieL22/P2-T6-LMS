import { ActionButton } from "../atoms/ActionButton";

/** Move one active sibling and submit the entire active order to the API. */
export function OrderControls({ ids, id, title, disabled, onReorder }: {
  ids: number[];
  id: number;
  title: string;
  disabled: boolean;
  onReorder: (ids: number[]) => void;
}) {
  const index = ids.indexOf(id);

  function move(direction: -1 | 1) {
    const next = [...ids];
    const destination = index + direction;
    [next[index], next[destination]] = [next[destination], next[index]];
    onReorder(next);
  }

  return (
    <div className="flex gap-2">
      <ActionButton aria-label={`Move ${title} up`} disabled={disabled || index <= 0} onClick={() => move(-1)}>↑</ActionButton>
      <ActionButton aria-label={`Move ${title} down`} disabled={disabled || index >= ids.length - 1} onClick={() => move(1)}>↓</ActionButton>
    </div>
  );
}
