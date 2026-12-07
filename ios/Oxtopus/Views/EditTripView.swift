import OxtopusCore
import PhotosUI
import SwiftUI

struct EditTripView: View {
    @Environment(\.oxtopusColors) private var c
    let trip: GroupSummary
    let onDismiss: () -> Void
    let onSave: (String, CurrencyOption, String?) -> Void

    @State private var tripName: String
    @State private var selectedCurrency: CurrencyOption
    @State private var customPhotoPath: String?
    @State private var errorText: String?

    @State private var selectedPhotoItem: PhotosPickerItem?
    @State private var showPhotoPicker = false
    @State private var showPhotoOptions = false
    @State private var pendingCropImage: UIImage?

    init(
        trip: GroupSummary,
        onDismiss: @escaping () -> Void,
        onSave: @escaping (String, CurrencyOption, String?) -> Void
    ) {
        self.trip = trip
        self.onDismiss = onDismiss
        self.onSave = onSave
        _tripName = State(initialValue: trip.name)
        _selectedCurrency = State(initialValue: trip.currency)
        _customPhotoPath = State(initialValue: trip.customPhotoPath)
    }

    var body: some View {
        let hasNameError = errorText != nil

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    HStack(spacing: 16) {
                        Button {
                            if customPhotoPath == nil {
                                showPhotoPicker = true
                            } else {
                                showPhotoOptions = true
                            }
                        } label: {
                            ZStack(alignment: .bottomTrailing) {
                                CategoryTile(
                                    iconKey: trip.icon,
                                    colorTheme: trip.colorTheme,
                                    size: 72,
                                    cornerRadius: 18,
                                    iconSize: 28,
                                    customPhotoPath: customPhotoPath
                                )
                                Image(systemName: "camera.fill")
                                    .font(.system(size: 11, weight: .bold))
                                    .foregroundStyle(c.onPrimary)
                                    .frame(width: 26, height: 26)
                                    .background(c.primary)
                                    .clipShape(Circle())
                                    .overlay(Circle().stroke(c.bg, lineWidth: 2))
                                    .offset(x: 4, y: 4)
                            }
                        }
                        .buttonStyle(.plain)

                        VStack(alignment: .leading, spacing: 4) {
                            Text("TRIP NAME")
                                .font(.system(size: 10, weight: .bold))
                                .tracking(0.6)
                                .foregroundStyle(hasNameError ? c.debt : c.muted)
                            TextField("Trip name", text: $tripName)
                                .textInputAutocapitalization(.words)
                                .font(.system(size: 18, weight: .bold))
                                .foregroundStyle(c.ink)
                                .onChange(of: tripName) { _, newValue in
                                    let cap = TripNameFormatter.capitalizeWords(newValue)
                                    if cap != newValue { tripName = cap }
                                    errorText = nil
                                }
                            Rectangle()
                                .fill(hasNameError ? c.debt : c.line)
                                .frame(height: hasNameError ? 2 : 1)
                        }
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        Text("Currency")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.muted)
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 84), spacing: 8)], spacing: 8) {
                            ForEach(CurrencyOption.allCases, id: \.code) { option in
                                let selected = option == selectedCurrency
                                SoftPillBadge(
                                    text: "\(option.code) \(option.symbol.trimmingCharacters(in: .whitespaces))",
                                    containerColor: selected ? c.mint : c.card,
                                    contentColor: selected ? c.primary : c.muted
                                ) {
                                    selectedCurrency = option
                                }
                            }
                        }
                    }

                    if let errorText {
                        Text(errorText)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(c.debt)
                    }
                }
                .padding(20)
            }
            .background(c.bg.ignoresSafeArea())
            .toolbarBackground(c.bg, for: .navigationBar)
            .navigationTitle("Edit trip")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        if customPhotoPath != trip.customPhotoPath {
                            PhotoStorageService.deletePhotoIfInternal(customPhotoPath)
                        }
                        onDismiss()
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let trimmed = TripNameFormatter.capitalizeWords(tripName.trimmingCharacters(in: .whitespacesAndNewlines))
                        guard !trimmed.isEmpty else {
                            errorText = "Enter a trip name"
                            return
                        }
                        if trip.customPhotoPath != customPhotoPath {
                            PhotoStorageService.deletePhotoIfInternal(trip.customPhotoPath)
                        }
                        onSave(trimmed, selectedCurrency, customPhotoPath)
                    }
                    .fontWeight(.bold)
                }
            }
            .confirmationDialog("Trip cover photo", isPresented: $showPhotoOptions) {
                Button("Change photo") { showPhotoPicker = true }
                if customPhotoPath != nil {
                    Button("Remove photo", role: .destructive) {
                        customPhotoPath = nil
                    }
                }
                Button("Cancel", role: .cancel) {}
            }
            .photosPicker(isPresented: $showPhotoPicker, selection: $selectedPhotoItem, matching: .images)
            .onChange(of: selectedPhotoItem) { _, item in
                guard let item else { return }
                Task {
                    if let data = try? await item.loadTransferable(type: Data.self),
                       let image = UIImage(data: data) {
                        pendingCropImage = image
                    }
                    selectedPhotoItem = nil
                }
            }
            .sheet(item: Binding(
                get: { pendingCropImage.map { IdentifiableImage(image: $0) } },
                set: { if $0 == nil { pendingCropImage = nil } }
            )) { item in
                PhotoCropSheet(
                    sourceImage: item.image,
                    shape: .coverBanner,
                    previewTitle: tripName.isEmpty ? "Trip cover" : tripName,
                    filePrefix: "trip",
                    onDismiss: { pendingCropImage = nil },
                    onPhotoSaved: { savedPath in
                        if customPhotoPath != trip.customPhotoPath {
                            PhotoStorageService.deletePhotoIfInternal(customPhotoPath)
                        }
                        customPhotoPath = savedPath
                        pendingCropImage = nil
                    }
                )
            }
        }
    }
}
