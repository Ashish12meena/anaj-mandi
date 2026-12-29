// @vitest-environment jsdom
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { Field } from './field'
import { SearchInput } from './SearchInput'

beforeEach(() => { vi.useFakeTimers() })
afterEach(() => { cleanup(); vi.useRealTimers() })

const box = () => screen.getByLabelText<HTMLInputElement>('Farmer')
const type = (text: string) => fireEvent.change(box(), { target: { value: text } })
const wait = (ms: number) => act(() => { vi.advanceTimersByTime(ms) })
const view = (value: string, onSearch: (q: string) => void) => <Field label="Farmer"><SearchInput value={value} onSearch={onSearch} /></Field>

it('searches once, after typing stops', () => {
  const search = vi.fn()
  render(view('', search))
  type('r'); wait(100); type('ra'); wait(100); type('ram')
  expect(search).not.toHaveBeenCalled()
  wait(400)
  expect(search).toHaveBeenCalledExactlyOnceWith('ram')
})

it('searches at once on Enter or on leaving the box, and not again', () => {
  const search = vi.fn()
  render(view('', search))
  type('ram'); fireEvent.keyDown(box(), { key: 'Enter' }); fireEvent.blur(box()); wait(1000)
  expect(search).toHaveBeenCalledExactlyOnceWith('ram')
})

it('keeps what was typed while its own search was coming back', () => {
  const search = vi.fn()
  const { rerender } = render(view('', search))
  type('ra'); wait(400); type('ram')
  rerender(view('ra', search))
  expect(box().value).toBe('ram')
})

it('empties when the filters are cleared', () => {
  const search = vi.fn()
  const { rerender } = render(view('ram', search))
  rerender(view('', search))
  expect(box().value).toBe('')
  wait(1000)
  expect(search).not.toHaveBeenCalled()
})

it('uses the newest handler, so a filter changed meanwhile is not lost', () => {
  const old = vi.fn(); const newest = vi.fn()
  const { rerender } = render(view('', old))
  type('ram'); rerender(view('', newest)); wait(400)
  expect(old).not.toHaveBeenCalled()
  expect(newest).toHaveBeenCalledExactlyOnceWith('ram')
})
