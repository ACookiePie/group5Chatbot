import test from 'node:test'
import assert from 'node:assert/strict'
import {
  mergeEarlierMessages,
  nextProposalStatus,
  proposalResultText,
} from '../src/views/chat/chat-utils.js'

test('mergeEarlierMessages prepends older messages sorted and deduplicated', () => {
  const existing = [{ id: 30 }, { id: 40 }]
  const incoming = [{ id: 20 }, { id: 10 }, { id: 30 }]
  const merged = mergeEarlierMessages(existing, incoming)
  assert.deepEqual(merged.map((item) => item.id), [10, 20, 30, 40])
})

test('mergeEarlierMessages keeps existing objects when ids collide', () => {
  const existing = [{ id: 1, content: 'current' }]
  const incoming = [{ id: 1, content: 'stale' }, { id: 2, content: 'older' }]
  const merged = mergeEarlierMessages(existing, incoming)
  assert.equal(merged.length, 2)
  assert.equal(merged.find((item) => item.id === 1).content, 'current')
})

test('proposalResultText reads message and error keys from string and object results', () => {
  assert.equal(proposalResultText('{"message":"已执行"}'), '已执行')
  assert.equal(proposalResultText('{"error":"预约时间冲突"}'), '预约时间冲突')
  assert.equal(proposalResultText({ error: '执行异常' }), '执行异常')
  assert.equal(proposalResultText('{"error":"执行异常"}'), '执行异常')
  assert.equal(proposalResultText('plain result'), 'plain result')
  assert.equal(proposalResultText(''), '')
})

test('nextProposalStatus maps action error codes for confirm and reject', () => {
  assert.equal(nextProposalStatus('confirm', 60001), 'EXPIRED')
  assert.equal(nextProposalStatus('reject', '60001'), 'EXPIRED')
  assert.equal(nextProposalStatus('confirm', 60002), 'PROCESSED')
  assert.equal(nextProposalStatus('reject', 60002), 'PROCESSED')
  assert.equal(nextProposalStatus('confirm', 40001), 'FAILED')
  assert.equal(nextProposalStatus('reject', 50000), 'PROPOSED')
})
