import SwiftUI
import UIKit

struct ConfettiView: UIViewRepresentable {

    func makeUIView(context: Context) -> ConfettiUIView {
        let view = ConfettiUIView()
        view.backgroundColor = .clear
        return view
    }

    func updateUIView(_ uiView: ConfettiUIView, context: Context) {}
}

final class ConfettiUIView: UIView {

    private let emitter = CAEmitterLayer()
    private var didStartEmitting = false

    override func layoutSubviews() {
        super.layoutSubviews()
        guard !didStartEmitting, bounds.width > 0 else { return }
        didStartEmitting = true

        emitter.emitterShape = .line
        emitter.emitterPosition = CGPoint(x: bounds.midX, y: -10)
        emitter.emitterSize = CGSize(width: bounds.width, height: 1)
        emitter.emitterCells = makeConfettiCells()
        emitter.frame = bounds
        layer.addSublayer(emitter)

        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { [weak self] in
            self?.emitter.birthRate = 0
        }
    }

    private func makeConfettiCells() -> [CAEmitterCell] {
        let colors: [UIColor] = [
            .systemRed, .systemBlue, .systemYellow,
            .systemGreen, .systemPurple, .systemOrange, .systemPink
        ]
        return colors.map { color in
            let cell = CAEmitterCell()
            cell.contents = makeRectImage(color: color)
            cell.birthRate = 10
            cell.lifetime = 3.5
            cell.velocity = 220
            cell.velocityRange = 80
            cell.emissionLongitude = .pi       // shoot downward
            cell.emissionRange = .pi / 5
            cell.spin = 4
            cell.spinRange = 3
            cell.scale = 0.6
            cell.scaleRange = 0.3
            cell.yAcceleration = 180
            cell.xAcceleration = 15
            cell.alphaSpeed = -0.25            // fade out over
            return cell
        }
    }

    private func makeRectImage(color: UIColor) -> CGImage? {
        let size = CGSize(width: 10, height: 6)
        UIGraphicsBeginImageContextWithOptions(size, false, 0)
        color.setFill()
        UIRectFill(CGRect(origin: .zero, size: size))
        let image = UIGraphicsGetImageFromCurrentImageContext()
        UIGraphicsEndImageContext()
        return image?.cgImage
    }
}

#Preview {
    ZStack {
        Color.ghibliBackground.ignoresSafeArea()
        ConfettiView()
    }
}
