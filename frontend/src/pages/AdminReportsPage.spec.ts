import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils';
import AdminReportsPage from './AdminReportsPage.vue';
import type { AdminReport } from '@/types/report';

vi.mock('@/api/apiClient', () => ({
  default: { get: vi.fn(), post: vi.fn() },
  extractErrorMessage: (err: any, fallback: string) => err?.response?.data?.error || fallback,
}));
import apiClient from '@/api/apiClient';

const report = (overrides: Partial<AdminReport> = {}): AdminReport => ({
  id: 'r1',
  type: 'POLICY',
  proposed: { allowedSizes: ['SMALL', 'MEDIUM'], indoorAllowed: true },
  description: '중형견도 받아 줬어요',
  status: 'PENDING',
  rejectReason: null,
  appliedChanges: null,
  createdAt: '2026-12-16T10:00:00+09:00',
  processedAt: null,
  reporterId: 'u1',
  reporterNickname: '제보자',
  place: {
    id: 'p1', name: '멍멍 카페', category: 'CAFE', categoryName: '카페', address: '서울',
    allowedSizes: ['SMALL'], maxWeightKg: null, indoorAllowed: false, outdoorAllowed: null, leashFreeZone: null,
    petPolicySource: 'TOURAPI', phone: '02-123-4567', operatingHours: null, hidden: false, adminHidden: false,
  },
  ...overrides,
});

const page = (content: AdminReport[], totalElements = content.length) => ({
  data: { success: true, data: { content, page: 0, size: 20, totalElements, totalPages: 1, hasNext: false } },
});

const mountPage = () => mount(AdminReportsPage, { global: { stubs: { RouterLink: RouterLinkStub } } });
const button = (wrapper: ReturnType<typeof mount>, text: string) => wrapper.findAll('button').find((b) => b.text() === text)!;

describe('AdminReportsPage (TSK-FE-044)', () => {
  beforeEach(() => {
    (apiClient.get as any).mockReset();
    (apiClient.post as any).mockReset();
  });

  it('대기 제보를 대기 수와 함께, 지금 값과 제보 값을 나란히 보여 준다', async () => {
    (apiClient.get as any).mockResolvedValue(page([report()], 3));
    const wrapper = mountPage();
    await flushPromises();

    expect(apiClient.get).toHaveBeenCalledWith('/admin/reports', { params: { status: 'PENDING', page: 0, size: 20 } });
    expect(wrapper.find('[data-testid="pending-count"]').text()).toBe('3');
    const rows = wrapper.findAll('[data-testid="admin-report-compare"] tbody tr').map((tr) => tr.findAll('td').map((td) => td.text()));
    expect(rows).toEqual([
      ['허용 크기', '소형', '소형·중형'],
      ['실내 동반', '불가', '가능'],
    ]);
    expect(wrapper.text()).toContain('중형견도 받아 줬어요');
  });

  it('그대로 승인하면 목록에서 빠지고 대기 수가 줄며 안내가 나온다', async () => {
    (apiClient.get as any).mockResolvedValue(page([report()], 3));
    (apiClient.post as any).mockResolvedValue({ data: { data: report({ status: 'APPROVED' }) } });
    const wrapper = mountPage();
    await flushPromises();

    await button(wrapper, '그대로 승인').trigger('click');
    await flushPromises();

    expect(apiClient.post).toHaveBeenCalledWith('/admin/reports/r1/approve', undefined);
    expect(wrapper.findAll('[data-testid="admin-report"]')).toHaveLength(0);
    expect(wrapper.find('[data-testid="pending-count"]').text()).toBe('2');
    expect(wrapper.text()).toContain('"멍멍 카페" 제보를 반영했어요.');
  });

  it('고쳐서 승인: 제보 값이 채워진 칸을 고쳐 그 값으로 보낸다', async () => {
    (apiClient.get as any).mockResolvedValue(page([report()]));
    (apiClient.post as any).mockResolvedValue({ data: { data: report({ status: 'APPROVED' }) } });
    const wrapper = mountPage();
    await flushPromises();

    await button(wrapper, '고쳐서 승인').trigger('click');
    // 중형견 빼기, 최대 체중 넣기
    await wrapper.findAll('label').find((l) => l.text() === '중형견')!.find('input').trigger('change');
    await wrapper.find('[data-testid="report-max-weight"]').setValue('8');
    await button(wrapper, '이 값으로 승인').trigger('click');
    await flushPromises();

    expect(apiClient.post).toHaveBeenCalledWith('/admin/reports/r1/approve', {
      policy: { allowedSizes: ['SMALL'], maxWeightKg: 8, indoorAllowed: true },
    });
  });

  it('거절은 사유가 있어야 보내고, 처리된 탭을 고르면 그 상태로 다시 불러온다', async () => {
    (apiClient.get as any).mockResolvedValue(page([report({ type: 'CLOSED', proposed: {} })]));
    (apiClient.post as any).mockResolvedValue({ data: { data: report({ status: 'REJECTED' }) } });
    const wrapper = mountPage();
    await flushPromises();

    expect(button(wrapper, '고쳐서 승인')).toBeUndefined(); // 폐업은 고칠 값이 없다
    await button(wrapper, '거절').trigger('click');
    await button(wrapper, '거절하기').trigger('click');
    expect(apiClient.post).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain('반영하지 않는 이유를 적어 주세요');

    await wrapper.find('[data-testid="admin-report-reject"] textarea').setValue('영업 중이에요');
    await button(wrapper, '거절하기').trigger('click');
    await flushPromises();
    expect(apiClient.post).toHaveBeenCalledWith('/admin/reports/r1/reject', { reason: '영업 중이에요' });

    (apiClient.get as any).mockResolvedValue(page([]));
    await button(wrapper, '반영 안 함').trigger('click');
    await flushPromises();
    expect(apiClient.get).toHaveBeenLastCalledWith('/admin/reports', { params: { status: 'REJECTED', page: 0, size: 20 } });
    expect(wrapper.text()).toContain('아직 처리한 제보가 없어요.');
  });
});
