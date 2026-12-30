/**
 * 单页工作台的区块清单：导航、滚动高亮、区块标题都从这里取，避免多处维护。
 * 顺序即页面自上而下的顺序，也对应一条完整的求职动线。
 */
export interface SectionMeta {
  /** 锚点 id，同时用作 DOM id 与 #hash */
  id: string
  /** 序号，区块标题与侧栏导航共用 */
  num: string
  /** 中文标题 */
  label: string
  /** 英文小标，排版用 */
  en: string
  /** 对应扣子工作流编号（有则展示 W 标签） */
  wf?: string
  /** 一句话说明这个区块解决什么问题 */
  lede: string
}

export const SECTIONS: SectionMeta[] = [
  {
    id: 'resume',
    num: '01',
    label: '简历解析',
    en: 'RESUME PARSING',
    wf: 'W1',
    lede: '上传 PDF 简历，先经扣子文件服务换取 file_id，再由 W1 工作流抽取姓名、联系方式、教育、经历与个人优势；预览确认后才写入简历库。',
  },
  {
    id: 'career',
    num: '02',
    label: '岗位推荐',
    en: 'CAREER ADVICE',
    wf: 'W5',
    lede: '依据简历内容，W5 推荐匹配的岗位方向，并给出就业趋势与薪资区间预测，先定方向再准备材料。',
  },
  {
    id: 'jd-library',
    num: '03',
    label: 'JD 模板库',
    en: 'JD LIBRARY',
    lede: '把常投岗位的 JD 存成模板，做匹配与模拟面试时一键取用，不必反复粘贴。',
  },
  {
    id: 'match',
    num: '04',
    label: '岗位匹配',
    en: 'JOB MATCHING',
    wf: 'W2',
    lede: '选一份简历、贴一段 JD（或从 JD 库直接取），W2 输出匹配分、等级、命中点、差距点与补强建议，结果入库并沉淀为技能缺口。',
  },
  {
    id: 'skill-gap',
    num: '05',
    label: '技能缺口',
    en: 'SKILL GAP',
    lede: '把历次匹配里 AI 指出的差距点去重、按出现次数排序，勾掉已经补上的项，缺口清单随每次匹配自动生长。',
  },
  {
    id: 'interview',
    num: '06',
    label: '模拟面试',
    en: 'MOCK INTERVIEW',
    wf: 'W3',
    lede: 'W3 两段式执行：先按简历与岗位生成 5 道面试题，再逐题评分，最后汇总总分与四维表现。',
  },
  {
    id: 'app-track',
    num: '07',
    label: '投递追踪',
    en: 'APPLICATIONS',
    lede: '把待投递、已投递、面试中、Offer、已结束的进展放进一块看板，拖拽卡片即可换阶段。',
  },
  {
    id: 'dashboard',
    num: '08',
    label: '求职周报',
    en: 'WEEKLY REPORT',
    wf: 'W4',
    lede: '聚合本周的匹配、面试与投递数据，由 W4 生成包含小结、亮点、风险与下周行动的周报，可直接复制或下载。',
  },
  {
    id: 'analytics',
    num: '09',
    label: '数据洞察',
    en: 'INSIGHTS',
    lede: '全部来自本地 MySQL 的统计口径：匹配分档、等级分布、平均分走势、面试得分序列与投递漏斗。',
  },
  {
    id: 'ops',
    num: '10',
    label: 'AI 工程化',
    en: 'LLMOPS',
    lede: 'Prompt 评测台把「纯 JSON、字段一致、不编造」等软约束变成可量化指标；调用监控审计每次工作流与智能体的耗时、成败与错误码。',
  },
  {
    id: 'settings',
    num: '11',
    label: '系统自检',
    en: 'SYSTEM CHECK',
    lede: '运行环境、接口清单、外部依赖的真实连通性与自检结果，出问题先看这里。',
  },
]

export const findSection = (id: string): SectionMeta =>
  SECTIONS.find((item) => item.id === id) || SECTIONS[0]

/** 首屏 anchor */
export const HERO_ID = 'top'
