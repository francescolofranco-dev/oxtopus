import OxtopusCore
import SwiftUI

struct TripActivityLogView: View {
    @Environment(\.oxtopusColors) private var c
    let detail: GroupDetailUiModel
    let onBack: () -> Void
    let onClickExpense: (ActivityItemUiModel) -> Void

    @State private var selectedFilter: TripActivityFilter = .all

    var body: some View {
        let trip = detail.summary
        let activitiesById = Dictionary(uniqueKeysWithValues: detail.activities.map { ($0.id, $0) })
        let filteredLogs = TripActivityLogHelper.filterLogs(detail.activityLogs, filter: selectedFilter)
        let daySections = TripActivityLogHelper.groupByDay(filteredLogs)
        let countWord = detail.activityLogs.count == 1 ? "event" : "events"

        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                // Top navigation header
                HStack(spacing: 12) {
                    Button(action: onBack) {
                        ZStack {
                            Circle().fill(c.card)
                            Circle().stroke(c.line, lineWidth: 1)
                            Image(systemName: "arrow.left")
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundStyle(c.ink)
                        }
                        .frame(width: 40, height: 40)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Back")

                    VStack(alignment: .leading, spacing: 2) {
                        Text("Activity log")
                            .font(.system(size: 21, weight: .bold))
                            .foregroundStyle(c.ink)
                            .lineLimit(1)
                        Text("\(trip.name) · \(detail.activityLogs.count) \(countWord)")
                            .font(.system(size: 13))
                            .foregroundStyle(c.muted)
                            .lineLimit(1)
                    }

                    Spacer()
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 12)

                // Category filter pills
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(TripActivityFilter.allCases) { filter in
                            let selected = filter == selectedFilter
                            Button {
                                selectedFilter = filter
                            } label: {
                                Text(filter.label)
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundStyle(selected ? c.onPrimary : c.ink)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 8)
                                    .background(selected ? c.primary : c.card)
                                    .clipShape(Capsule())
                                    .overlay(
                                        Capsule().stroke(selected ? Color.clear : c.line, lineWidth: 1)
                                    )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 18)
                    .padding(.vertical, 6)
                }

                if daySections.isEmpty {
                    CardListContainer {
                        VStack(spacing: 8) {
                            ZStack {
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .fill(c.mint)
                                    .frame(width: 44, height: 44)
                                Image(systemName: "waveform.path.ecg")
                                    .font(.system(size: 19, weight: .semibold))
                                    .foregroundStyle(c.primary)
                            }
                            Text(selectedFilter == .all
                                ? "No activity yet"
                                : "No \(selectedFilter.label.lowercased()) activity yet")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundStyle(c.ink)
                            Text("Expenses, edits, settlements, members, and settings changes in \(trip.name) will show up here.")
                                .font(.system(size: 13))
                                .foregroundStyle(c.muted)
                                .multilineTextAlignment(.center)
                        }
                        .padding(22)
                        .frame(maxWidth: .infinity)
                    }
                    .padding(.horizontal, 18)
                    .padding(.top, 18)
                } else {
                    VStack(alignment: .leading, spacing: 6) {
                        ForEach(daySections) { section in
                            Text(section.label.uppercased())
                                .font(.system(size: 11, weight: .bold))
                                .tracking(0.8)
                                .foregroundStyle(c.muted)
                                .padding(.top, 14)
                                .padding(.bottom, 4)
                                .padding(.leading, 4)

                            CardListContainer(cornerRadius: 18) {
                                ForEach(Array(section.items.enumerated()), id: \.element.id) { idx, log in
                                    if idx > 0 {
                                        Divider().overlay(c.line)
                                    }
                                    let linkedExpense = log.relatedExpenseId.flatMap { activitiesById[$0] }
                                    activityRow(
                                        log: log,
                                        fallbackCurrency: trip.currency,
                                        linkedExpense: linkedExpense
                                    )
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 18)
                    .padding(.bottom, 32)
                }
            }
        }
        .background(c.bg.ignoresSafeArea())
    }

    @ViewBuilder
    private func activityRow(
        log: TripActivityLogUiModel,
        fallbackCurrency: CurrencyOption,
        linkedExpense: ActivityItemUiModel?
    ) -> some View {
        let style = visualStyle(for: log.eventType)
        let timeLabel = TripActivityLogHelper.formatTime(epochMs: log.createdAtEpochMs)
        let content = HStack(alignment: .top, spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 11, style: .continuous)
                    .fill(style.bg)
                    .frame(width: 38, height: 38)
                Image(systemName: style.symbol)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(style.fg)
            }

            VStack(alignment: .leading, spacing: 3) {
                Text(log.headline)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(c.ink)
                    .lineLimit(2)
                    .multilineTextAlignment(.leading)

                if !log.detail.isEmpty {
                    Text(log.detail)
                        .font(.system(size: 12.5))
                        .foregroundStyle(c.muted)
                        .lineLimit(3)
                        .multilineTextAlignment(.leading)
                }

                Text(linkedExpense != nil ? "\(timeLabel) · View expense" : timeLabel)
                    .font(.system(size: 11.5, weight: linkedExpense != nil ? .medium : .regular))
                    .foregroundStyle(linkedExpense != nil ? c.primary : c.muted)
            }

            Spacer(minLength: 8)

            if let amount = log.amountCents, amount > 0 {
                let resolvedCurrency = log.currency ?? fallbackCurrency
                let amountColor: Color = {
                    switch log.eventType {
                    case .expenseDeleted: return c.debt
                    case .settlementRecorded: return c.primary
                    default: return c.ink
                    }
                }()
                Text(CurrencyFormatter.format(amount, currency: resolvedCurrency))
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(amountColor)
                    .padding(.top, 1)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 13)
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())

        if let linkedExpense {
            Button {
                onClickExpense(linkedExpense)
            } label: {
                content
            }
            .buttonStyle(.plain)
        } else {
            content
        }
    }

    private func visualStyle(for eventType: TripActivityEventType) -> (symbol: String, bg: Color, fg: Color) {
        switch eventType {
        case .expenseAdded:
            return ("doc.text", c.mint, c.primary)
        case .expenseUpdated:
            return ("pencil", c.skyBg, c.skyFg)
        case .expenseDeleted:
            return ("trash", c.coralBg, c.debt)
        case .settlementRecorded:
            return ("arrow.left.arrow.right", c.mint, c.primary)
        case .tripSettled:
            return ("checkmark", c.mint, c.primary)
        case .tripReopened:
            return ("arrow.uturn.backward", c.sandBg, c.sandFg)
        case .memberJoined:
            return ("person.badge.plus", c.mint, c.primary)
        case .memberRemoved, .memberLeft:
            return ("rectangle.portrait.and.arrow.right", c.coralBg, c.debt)
        case .tripCreated:
            return ("airplane", c.mint, c.primary)
        case .tripUpdated:
            return ("gearshape", c.lilacBg, c.lilacFg)
        case .currencyConverted:
            return ("arrow.left.arrow.right", c.lilacBg, c.lilacFg)
        }
    }
}
