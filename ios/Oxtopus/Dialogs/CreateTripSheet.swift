import OxtopusCore
import PhotosUI
import SwiftUI

struct CreateTripSheet: View {
    @Environment(\.oxtopusColors) private var c
    let onDismiss: () -> Void
    let onSave: (String, CurrencyOption, String?) -> Void

    @State private var tripName = ""
    @State private var selectedCurrency: CurrencyOption = .eur
    @State private var customPhotoPath: String?
    @State private var errorMessage: String?

    @State private var selectedPhotoItem: PhotosPickerItem?
    @State private var showPhotoPicker = false
    @State private var pendingCropImage: UIImage?
    @State private var didSave = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    TripCoverPickerCard(
                        tripName: tripName,
                        customPhotoPath: customPhotoPath,
                        onPickPhoto: { showPhotoPicker = true },
                        onRemovePhoto: customPhotoPath != nil ? {
                            let old = customPhotoPath
                            customPhotoPath = nil
                            PhotoStorageService.deletePhotoIfInternal(old)
                        } : nil
                    )

                    let hasNameError = errorMessage != nil
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Trip name")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(hasNameError ? c.debt : c.muted)
                        TextField("Weekend In Lisbon, Alps Ski…", text: $tripName)
                            .foregroundStyle(c.ink)
                            .textInputAutocapitalization(.words)
                            .padding(14)
                            .background(c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .stroke(hasNameError ? c.debt : c.line, lineWidth: hasNameError ? 1.5 : 1)
                            )
                            .onChange(of: tripName) { _, newValue in
                                let cap = TripNameFormatter.capitalizeWords(newValue)
                                if cap != newValue { tripName = cap }
                                errorMessage = nil
                            }
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        Text("Currency")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(c.muted)
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 84), spacing: 8)], spacing: 8) {
                            ForEach(CurrencyOption.allCases, id: \.code) { option in
                                let selected = option == selectedCurrency
                                SoftPillBadge(
                                    text: "\(option.code) \(option.symbol.trimmingCharacters(in: .whitespaces))",
                                    containerColor: selected ? c.mint : c.bg,
                                    contentColor: selected ? c.primary : c.muted
                                ) {
                                    selectedCurrency = option
                                }
                            }
                        }
                    }

                    Text("Once created, share the unique invite link so friends can join directly.")
                        .font(.system(size: 13))
                        .foregroundStyle(c.muted)

                    if let errorMessage {
                        Text(errorMessage)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(c.debt)
                    }

                    HStack(spacing: 10) {
                        OxtopusButton(title: "Cancel", isSecondary: true) {
                            PhotoStorageService.deletePhotoIfInternal(customPhotoPath)
                            onDismiss()
                        }
                        OxtopusButton(title: "Create trip") {
                            let trimmed = TripNameFormatter.capitalizeWords(tripName.trimmingCharacters(in: .whitespacesAndNewlines))
                            guard !trimmed.isEmpty else {
                                errorMessage = "Enter a trip name."
                                return
                            }
                            didSave = true
                            onSave(trimmed, selectedCurrency, customPhotoPath)
                        }
                    }
                    .padding(.top, 4)
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Create a trip")
            .navigationBarTitleDisplayMode(.inline)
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
                    previewTitle: tripName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "New trip" : tripName,
                    filePrefix: "trip",
                    onDismiss: { pendingCropImage = nil },
                    onPhotoSaved: { savedPath in
                        let old = customPhotoPath
                        customPhotoPath = savedPath
                        PhotoStorageService.deletePhotoIfInternal(old)
                        pendingCropImage = nil
                    }
                )
            }
        }
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
        .onDisappear {
            if !didSave {
                PhotoStorageService.deletePhotoIfInternal(customPhotoPath)
            }
        }
    }
}

struct IdentifiableImage: Identifiable {
    let id = UUID()
    let image: UIImage
}
