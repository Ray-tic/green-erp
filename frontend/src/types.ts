export interface Violation {
  field: string;
  message: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Category {
  id: number;
  name: string;
  description: string | null;
  active: boolean;
}

export interface Warehouse {
  id: number;
  code: string;
  name: string;
  address: string | null;
  active: boolean;
}

export interface Product {
  id: number;
  reference: string;
  name: string;
  description: string | null;
  categoryId: number;
  categoryName: string;
  unit: string;
  minimumThreshold: number;
  active: boolean;
}

export interface StorageLocation {
  id: number;
  warehouseId: number;
  warehouseCode: string;
  code: string;
  name: string;
  description: string | null;
  active: boolean;
}

export interface Placement {
  productId: number;
  productReference: string;
  productName: string;
  unit: string;
  warehouseId: number;
  warehouseCode: string;
  total: number;
  unassigned: number;
  locations: { locationId: number; locationCode: string; locationName: string; active: boolean; quantity: number }[];
}

export interface StockLevel {
  productId: number;
  productReference: string;
  productName: string;
  warehouseId: number;
  warehouseCode: string;
  warehouseName: string;
  quantity: number;
  unit: string;
}

export interface StockMovement {
  id: number;
  productReference: string;
  warehouseCode: string;
  type: "ENTRY" | "EXIT" | "TRANSFER_IN" | "TRANSFER_OUT";
  quantity: number;
  balanceAfter: number;
  reason: string | null;
  externalReference: string | null;
  performedBy: string;
  createdAt: string;
}

export interface Customer {
  id: number;
  code: string;
  name: string;
  email: string | null;
  phone: string | null;
  address: string | null;
  active: boolean;
}

export type SalesOrderStatus = "DRAFT" | "CONFIRMED" | "DELIVERED" | "CANCELLED";

export interface SalesOrderLine {
  id: number;
  productId: number;
  productReference: string;
  productName: string;
  unit: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}

export interface SalesOrder {
  id: number;
  number: string;
  customerId: number;
  customerName: string;
  warehouseId: number;
  warehouseCode: string;
  status: SalesOrderStatus;
  currency: string;
  totalAmount: number;
  notes: string | null;
  createdBy: string;
  createdAt: string;
  confirmedAt: string | null;
  deliveredAt: string | null;
  cancelledAt: string | null;
  lines: SalesOrderLine[];
}

export type InvoiceStatus = "ISSUED" | "PAID" | "CANCELLED";

export interface InvoiceLine {
  id: number;
  productReference: string;
  productName: string;
  unit: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}

export interface Invoice {
  id: number;
  number: string;
  orderId: number;
  orderNumber: string;
  customerId: number;
  customerName: string;
  status: InvoiceStatus;
  overdue: boolean;
  currency: string;
  totalAmount: number;
  issuedOn: string;
  dueOn: string;
  paidAt: string | null;
  cancelledAt: string | null;
  createdBy: string;
  lines: InvoiceLine[];
}

export interface Supplier {
  id: number;
  name: string;
  email: string | null;
  phone: string | null;
  country: string;
  address: string | null;
  active: boolean;
}

export type RequestStatus = "PENDING_VALIDATION" | "VALIDATED" | "ORDERED" | "CANCELLED";
export type DataQuality = "DECLARED" | "ESTIMATED" | "VERIFIED";

export interface PurchaseRequest {
  id: number;
  productId: number;
  productReference: string;
  productName: string;
  unit: string;
  requestedQuantity: number;
  status: RequestStatus;
  sourceEventId: string | null;
  reason: string | null;
  createdBy: string;
  createdAt: string;
}

export interface Offer {
  id: number;
  purchaseRequestId: number;
  supplierId: number;
  supplierName: string;
  unitPrice: number;
  currency: string;
  leadTimeDays: number;
  originCountry: string;
  transportMode: "ROAD" | "SEA" | "AIR" | "RAIL";
  co2ePerUnitKg: number | null;
  dataQuality: DataQuality | null;
  validUntil: string | null;
  status: "SUBMITTED" | "SELECTED" | "REJECTED";
}

export interface ComparisonEntry {
  offer: Offer;
  totalPrice: number;
  priceScore: number;
  leadTimeScore: number;
  environmentScore: number | null;
  weightedScore: number;
  rank: number;
  scoredCriteria: string[];
  missingCriteria: string[];
}

export interface Comparison {
  purchaseRequestId: number;
  requestedQuantity: number;
  entries: ComparisonEntry[];
}

export type OrderStatus = "CREATED" | "SENT" | "PARTIALLY_RECEIVED" | "RECEIVED" | "CANCELLED";

export type DeliveryStatus = "PLANNED" | "IN_TRANSIT" | "DELIVERED" | "CANCELLED";

export interface Delivery {
  id: number;
  purchaseOrderId: number;
  supplierName: string;
  productReference: string;
  unit: string;
  quantity: number;
  carrier: string | null;
  trackingReference: string | null;
  status: DeliveryStatus;
  expectedOn: string;
  shippedAt: string | null;
  deliveredAt: string | null;
  late: boolean;
  delayDays: number;
  createdBy: string;
  createdAt: string;
}

export interface EvaluationCriterion {
  code: string;
  label: string;
  score: number | null;
  weight: number;
  basis: string;
}

export interface SupplierEvaluation {
  supplierId: number;
  supplierName: string;
  active: boolean;
  overallScore: number | null;
  criteria: EvaluationCriterion[];
  missingCriteria: string[];
  counts: {
    ordersEngaged: number;
    ordersReceived: number;
    ordersCancelled: number;
    ordersOnTime: number;
    ordersLate: number;
    averageDelayDays: number | null;
    ratingsCount: number;
    averageRating: number | null;
    ordersWithEnvironmentalData: number;
    ordersWithoutEnvironmentalData: number;
  };
}

export interface ProvenanceLine {
  purchaseOrderId: number;
  supplierName: string;
  originCountry: string;
  transportMode: string;
  co2ePerUnitKg: number | null;
  dataQuality: "DECLARED" | "ESTIMATED" | "VERIFIED" | null;
  receivedQuantity: number;
  unit: string;
  lastReceivedAt: string | null;
  lotReferences: string[];
}

export interface Provenance {
  productId: number;
  productReference: string | null;
  unit: string | null;
  totalReceived: number;
  byOrigin: { originCountry: string; quantity: number; sharePercent: number }[];
  lines: ProvenanceLine[];
}

export interface PurchaseOrder {
  supplierId: number;
  leadTimeDays: number | null;
  sentAt: string | null;
  expectedDeliveryOn: string | null;
  id: number;
  supplierName: string;
  productReference: string;
  productName: string;
  unit: string;
  quantity: number;
  receivedQuantity: number;
  unitPrice: number;
  currency: string;
  totalPrice: number;
  co2ePerUnitKg: number | null;
  dataQuality: DataQuality | null;
  status: OrderStatus;
}

export interface Kpi {
  metric: string;
  dimension: string | null;
  value: number | null;
  unit: string | null;
  note: string | null;
}

export interface DashboardSection {
  section: string;
  title: string;
  status: "AVAILABLE" | "UNAVAILABLE" | "NO_DATA";
  source: string | null;
  collectedAt: string | null;
  periodFrom: string | null;
  periodTo: string | null;
  message: string | null;
  lastAvailableAt: string | null;
  stale: boolean;
  kpis: Kpi[];
}

export interface Dashboard {
  generatedAt: string;
  snapshotTakenAt: string | null;
  sections: DashboardSection[];
}

export interface HistoryPoint {
  takenAt: string;
  dimension: string | null;
  value: number | null;
  unit: string | null;
  note: string | null;
}

export interface AlertItem {
  type: "LOW_STOCK" | "LATE_DELIVERY" | "OVERDUE_INVOICE" | "ENVIRONMENT";
  severity: "CRITICAL" | "WARNING";
  title: string;
  detail: string;
  source: string;
}

export interface AlertList {
  generatedAt: string;
  alerts: AlertItem[];
  unavailableSources: string[];
}

export interface ReportInfo {
  id: number;
  fileName: string;
  sizeBytes: number;
}

export interface ResourceType {
  id: number;
  code: string;
  name: string;
  unit: string;
  active: boolean;
}

export interface EmissionFactor {
  id: number;
  activityType: "RESOURCE" | "WASTE";
  subjectCode: string;
  valueKgCo2ePerUnit: number;
  unit: string;
  source: string;
  validFrom: string;
  validTo: string | null;
  demoData: boolean;
}

export interface EnvironmentPeriod {
  period: string;
  consumptionByResource: Record<string, number>;
  wasteKg: number;
  recycledKg: number;
  recyclingRatePercent: number | null;
  emissionsKgCo2e: number | null;
  recordsWithoutEmissionCalculation: number;
  recordsNotVerified: number;
  purchaseEmissionsKgCo2e: number | null;
  purchaseReceptionsWithoutEmissionData: number;
}

export interface EnvironmentSummary {
  consumptionUnits: Record<string, string>;
  emissionsAreEstimates: boolean;
  total: EnvironmentPeriod;
  warnings: string[];
}

export interface Alert {
  id: number;
  thresholdName: string;
  periodMonth: string;
  observedValue: number;
  limitValue: number;
  unit: string;
  status: "OPEN" | "ACKNOWLEDGED";
  message: string;
  acknowledgedBy: string | null;
}

export interface Threshold {
  id: number;
  name: string;
  metric: "CONSUMPTION" | "WASTE" | "EMISSIONS";
  subjectCode: string | null;
  site: string | null;
  limitValue: number;
  unit: string;
  active: boolean;
}

export interface PurchaseEmission {
  id: number;
  receptionId: number;
  purchaseOrderId: number;
  productReference: string;
  supplierName: string;
  quantity: number;
  unit: string;
  co2ePerUnitKg: number | null;
  dataQuality: DataQuality | null;
  resultKgCo2e: number | null;
  status: "CALCULATED" | "NO_ENVIRONMENTAL_DATA";
  estimate: boolean | null;
  source: string;
  receivedOn: string;
}
