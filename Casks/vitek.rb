cask "vitek" do
  version "20261228.1.001"
  sha256 "54865fd127de8f4c2624c2cc1df07d744b660dcd4ce31591c1148aa94f445a08"

  url "https://github.com/thebinh9905/viTek/releases/download/#{version}/viTek-#{version}.dmg"
  name "viTek"
  desc "100% Swift 6 Native Vietnamese input method for macOS"
  homepage "https://github.com/thebinh9905/viTek"

  depends_on macos: ">= :sonoma"
  depends_on arch: :arm64

  app "Cài viTek.app"

  uninstall quit:   "io.github.thebinh9905.inputmethod.viTek",
            delete: "~/Library/Input Methods/viTek.app"

  zap trash: [
    "~/Library/Input Methods/viTek.app",
    "~/Library/Preferences/io.github.thebinh9905.inputmethod.viTek.plist",
    "~/Library/Logs/viTek",
  ]

  caveats <<~EOS
    Mở "Cài viTek" trong Applications một lần để đăng ký và kích hoạt nguồn nhập tiếng Việt viTek.
  EOS
end
